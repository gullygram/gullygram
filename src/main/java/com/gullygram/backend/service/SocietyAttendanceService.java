package com.gullygram.backend.service;

import com.gullygram.backend.config.AgeBandProperties;
import com.gullygram.backend.entity.*;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Attendance and session balances for society roster members.
 *
 * <p>Enrollment is session-based: a member holds a balance of prepaid sessions
 * and each attended class consumes one. Only presence is recorded, so there is
 * no register and no count of sessions held.
 *
 * <p>The balance is always derived — {@code SUM(grants) - live consuming
 * attendance} — never cached. A stored counter would drift from the history it
 * summarises with no way to tell which is right, and deriving it makes an undo
 * return its credit by construction.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SocietyAttendanceService {

    private final SocietyRepository societyRepository;
    private final SocietySportRepository societySportRepository;
    private final SocietyMemberRepository societyMemberRepository;
    private final SocietyAttendanceRepository attendanceRepository;
    private final SocietySessionGrantRepository grantRepository;
    private final SocietyMemberProgressRepository progressRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final SocietyBadgeCalculator badges;
    private final AgeBandProperties ageBands;
    private final SocietyClassRepository classRepository;
    private final SocietyClassSessionRepository sessionRepository;

    // ── roster for marking ────────────────────────────────────────────────

    /**
     * The roster a coach or admin marks against: active members of one sport
     * with balance, today's mark, and current level.
     */
    @Transactional(readOnly = true)
    public List<RosterRow> roster(UUID societySportId, LocalDate date) {
        SocietySport sport = sportOrThrow(societySportId);
        rejectFutureDate(date);

        Map<UUID, Integer> grantedByMember = grantedTotals(societySportId);
        // Two different counts on purpose: consumed drives the balance, live is
        // "classes attended" and includes free trial sessions.
        Map<UUID, Long> consumedByUser = consumedCounts(societySportId);
        Map<UUID, Long> attendedByUser = liveCounts(societySportId);
        Set<UUID> markedToday = new HashSet<>();
        for (SocietyAttendance a : attendanceRepository.findLiveForSportOnDate(societySportId, date)) {
            markedToday.add(a.getUser().getId());
        }
        Map<UUID, String> stageByMember = new HashMap<>();
        for (SocietyMemberProgress p : progressRepository.findBySportId(societySportId)) {
            stageByMember.put(p.getSocietyMember().getId(), p.getCurrentStage());
        }

        List<RosterRow> rows = new ArrayList<>();
        for (SocietyMember m : societyMemberRepository.findBySociety(sport.getSociety().getId())) {
            if (!m.getSocietySport().getId().equals(societySportId)) continue;
            // Inactive members keep their history and balance but drop off the
            // screen — they are not attending.
            if (m.getStatus() == SocietyMember.Status.INACTIVE) continue;

            int granted = grantedByMember.getOrDefault(m.getId(), 0);
            long consumed = consumedByUser.getOrDefault(m.getUser().getId(), 0L);
            long attended = attendedByUser.getOrDefault(m.getUser().getId(), 0L);
            rows.add(new RosterRow(
                m.getId(),
                m.getUser().getId(),
                m.getUser().getProfile() != null ? m.getUser().getProfile().getRealName() : null,
                m.getAge(),
                ageBands.categoryFor(m.getAge()),
                m.getStatus().name(),
                granted,
                (int) attended,
                granted - (int) consumed,
                m.getStatus() == SocietyMember.Status.TRIAL,
                markedToday.contains(m.getUser().getId()),
                stageByMember.get(m.getId())
            ));
        }
        rows.sort(Comparator.comparing(r -> r.name() == null ? "" : r.name().toLowerCase()));
        return rows;
    }

    // ── marking ───────────────────────────────────────────────────────────

    /**
     * Record that a member attended on a date. Idempotent: a second call for the
     * same day returns the existing mark rather than consuming another session.
     */
    @Transactional
    public MarkResult markPresent(UUID societySportId, UUID userId, LocalDate date, UUID markedBy) {
        SocietySport sport = sportOrThrow(societySportId);
        rejectFutureDate(date);
        SocietyMember member = activeMemberOrThrow(societySportId, userId);

        Optional<SocietyAttendance> existing = attendanceRepository.findLive(societySportId, userId, date);
        if (existing.isPresent()) {
            return new MarkResult(existing.get().getId(), balanceOf(member), false);
        }

        // A trial session is free. Frozen here rather than derived later, so
        // converting to ENROLLED never retroactively charges past trials.
        boolean consumes = member.getStatus() != SocietyMember.Status.TRIAL;
        int before = balanceOf(member);

        SocietyAttendance saved = attendanceRepository.save(SocietyAttendance.builder()
            .societySport(sport)
            .user(member.getUser())
            .sessionDate(date)
            .consumedSession(consumes)
            .markedBy(markedBy)
            .build());

        int after = consumes ? before - 1 : before;

        if (consumes && before > 0 && after <= 0) {
            // Fire on the transition only, so a member who keeps attending at
            // -1, -2, -3 produces one alert rather than a stream.
            notifyAdmins(memberName(member) + " has run out of sessions for "
                + sport.getName() + " at " + sport.getSociety().getName() + ".");
        }
        if (!consumes && attendanceRepository.countConsumed(societySportId, userId) == 0) {
            long trialCount = attendanceRepository.findLiveHistory(societySportId, userId).size();
            if (trialCount == 1) {
                notifyAdmins(memberName(member) + " attended a free trial session for "
                    + sport.getName() + ". Convert them to enrolled or close the trial.");
            }
        }

        return new MarkResult(saved.getId(), after, true);
    }

    /**
     * Undo a mark. Voids rather than deletes, so "my child attended, why did the
     * balance not move?" stays answerable; the credit returns because the
     * balance is derived.
     */
    @Transactional
    public MarkResult voidMark(UUID societySportId, UUID userId, LocalDate date, UUID voidedBy) {
        sportOrThrow(societySportId);
        SocietyMember member = memberOrThrow(societySportId, userId);

        SocietyAttendance mark = attendanceRepository.findLive(societySportId, userId, date)
            .orElseThrow(() -> new ResourceNotFoundException("No attendance recorded for that day"));
        mark.setVoidedAt(LocalDateTime.now());
        mark.setVoidedBy(voidedBy);
        attendanceRepository.save(mark);

        return new MarkResult(mark.getId(), balanceOf(member), false);
    }

    // ── grants ────────────────────────────────────────────────────────────

    /** Add sessions to a member's balance. Negative corrects a mis-typed grant. */
    @Transactional
    public int grantSessions(UUID societyMemberId, int sessions, String note, UUID grantedBy) {
        if (sessions == 0) {
            throw new BadRequestException("Enter a number of sessions to add or remove");
        }
        SocietyMember member = societyMemberRepository.findById(societyMemberId)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found"));

        grantRepository.save(SocietySessionGrant.builder()
            .societyMember(member)
            .sessions(sessions)
            .note(note != null && !note.isBlank() ? note.trim() : null)
            .grantedBy(grantedBy)
            .build());

        return balanceOf(member);
    }

    @Transactional(readOnly = true)
    public List<GrantRow> grantHistory(UUID societyMemberId) {
        return grantRepository.findBySocietyMemberIdOrderByCreatedAtDesc(societyMemberId).stream()
            .map(g -> new GrantRow(g.getId(), g.getSessions(), g.getNote(), g.getCreatedAt()))
            .toList();
    }

    // ── history / balances ────────────────────────────────────────────────

    /** Attendance for one member+sport including voided rows — the admin trail. */
    @Transactional(readOnly = true)
    public List<AttendanceRow> history(UUID societySportId, UUID userId) {
        return attendanceRepository.findAllForMember(societySportId, userId).stream()
            .map(a -> new AttendanceRow(a.getId(), a.getSessionDate(),
                Boolean.TRUE.equals(a.getConsumedSession()), a.getVoidedAt() != null))
            .toList();
    }

    /** Live attended dates for a member+sport, for streaks and the parent view. */
    @Transactional(readOnly = true)
    public List<LocalDate> attendedDates(UUID societySportId, UUID userId) {
        return attendanceRepository.findLiveHistory(societySportId, userId).stream()
            .map(SocietyAttendance::getSessionDate)
            .toList();
    }

    /**
     * Derived balance for one member. Transactional because it walks the member's
     * lazy sport association, which is otherwise detached when called straight
     * from a controller.
     */
    @Transactional(readOnly = true)
    public int balanceOf(SocietyMember member) {
        Integer granted = grantRepository.sumForMember(member.getId());
        long consumed = attendanceRepository.countConsumed(
            member.getSocietySport().getId(), member.getUser().getId());
        return (granted == null ? 0 : granted) - (int) consumed;
    }

    @Transactional(readOnly = true)
    public SocietyBadgeCalculator.Progress progressFor(UUID societySportId, UUID userId, LocalDate today) {
        return badges.compute(attendedDates(societySportId, userId), today);
    }

    // ── helpers ───────────────────────────────────────────────────────────

    private Map<UUID, Integer> grantedTotals(UUID sportId) {
        Map<UUID, Integer> out = new HashMap<>();
        for (Object[] row : grantRepository.sumBySportGroupedByMember(sportId)) {
            out.put((UUID) row[0], ((Number) row[1]).intValue());
        }
        return out;
    }

    private Map<UUID, Long> consumedCounts(UUID sportId) {
        Map<UUID, Long> out = new HashMap<>();
        for (Object[] row : attendanceRepository.countConsumedBySportGroupedByUser(sportId)) {
            out.put((UUID) row[0], ((Number) row[1]).longValue());
        }
        return out;
    }

    private Map<UUID, Long> liveCounts(UUID sportId) {
        Map<UUID, Long> out = new HashMap<>();
        for (Object[] row : attendanceRepository.countLiveBySportGroupedByUser(sportId)) {
            out.put((UUID) row[0], ((Number) row[1]).longValue());
        }
        return out;
    }

    /**
     * Assert a sport belongs to the society in the request path. Without this, a
     * sport id from one society could be used to write into it through another
     * society's URL.
     */
    @Transactional(readOnly = true)
    public SocietySport requireSportInSociety(UUID societyId, UUID societySportId) {
        SocietySport sport = sportOrThrow(societySportId);
        if (!sport.getSociety().getId().equals(societyId)) {
            throw new ResourceNotFoundException("Sport not found");
        }
        return sport;
    }

    /** Same scoping for a roster member reached by member id. */
    @Transactional(readOnly = true)
    public SocietyMember requireMemberInSociety(UUID societyId, UUID societyMemberId) {
        SocietyMember member = societyMemberRepository.findById(societyMemberId)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        if (member.getSocietySport() == null || member.getSocietySport().getSociety() == null
                || !member.getSocietySport().getSociety().getId().equals(societyId)) {
            throw new ResourceNotFoundException("Member not found");
        }
        return member;
    }

    private SocietySport sportOrThrow(UUID societySportId) {
        SocietySport sport = societySportRepository.findById(societySportId)
            .orElseThrow(() -> new ResourceNotFoundException("Sport not found"));
        if (sport.getSociety() == null || Boolean.TRUE.equals(sport.getSociety().getDeleted())) {
            throw new ResourceNotFoundException("Sport not found");
        }
        return sport;
    }

    private SocietyMember memberOrThrow(UUID sportId, UUID userId) {
        return societyMemberRepository.findBySocietySportIdAndUserId(sportId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("That person is not on this sport's roster"));
    }

    private SocietyMember activeMemberOrThrow(UUID sportId, UUID userId) {
        SocietyMember member = memberOrThrow(sportId, userId);
        if (member.getStatus() == SocietyMember.Status.INACTIVE) {
            throw new BadRequestException("That member is inactive — reactivate them first");
        }
        return member;
    }

    private void rejectFutureDate(LocalDate date) {
        if (date.isAfter(LocalDate.now())) {
            throw new BadRequestException("You can't record a class that hasn't happened yet");
        }
    }

    private String memberName(SocietyMember member) {
        return member.getUser().getProfile() != null && member.getUser().getProfile().getRealName() != null
            ? member.getUser().getProfile().getRealName() : "A member";
    }

    /**
     * Operational alerts to every admin. Fire-and-forget: a notification failure
     * must never roll back the attendance it was reporting on.
     */
    private void notifyAdmins(String message) {
        try {
            for (User admin : userRepository.findAllByRole(User.Role.ADMIN)) {
                notificationService.createInApp(admin.getId(),
                    Notification.NotificationType.MEMBERSHIP, null,
                    "SOCIETY_SESSIONS", null, message);
            }
        } catch (Exception e) {
            log.warn("Could not notify admins: {}", e.getMessage());
        }
    }

    // ── class management ──────────────────────────────────────────────────

    @Transactional
    public SocietyClass createClass(UUID societyId, UUID sportId, String name, String dayOfWeek,
            java.time.LocalTime startTime, java.time.LocalTime endTime, Integer maxStudents, UUID coachId) {
        SocietySport sport = requireSportInSociety(societyId, sportId);

        User coach = null;
        if (coachId != null) {
            coach = userRepository.findById(coachId)
                .orElseThrow(() -> new ResourceNotFoundException("Coach not found"));
        }

        SocietyClass societyClass = SocietyClass.builder()
            .society(sport.getSociety())
            .societySport(sport)
            .name(name)
            .dayOfWeek(dayOfWeek)
            .startTime(startTime)
            .endTime(endTime)
            .maxStudents(maxStudents)
            .coach(coach)
            .deleted(false)
            .build();

        return classRepository.save(societyClass);
    }

    @Transactional
    public SocietyClass updateClass(UUID societyId, UUID sportId, UUID classId, String name, String dayOfWeek,
            java.time.LocalTime startTime, java.time.LocalTime endTime, Integer maxStudents, UUID coachId) {
        requireSportInSociety(societyId, sportId);

        SocietyClass societyClass = classRepository.findByIdAndDeletedFalse(classId)
            .orElseThrow(() -> new ResourceNotFoundException("Class not found"));

        if (!societyClass.getSocietySport().getId().equals(sportId)) {
            throw new BadRequestException("Class does not belong to this sport");
        }

        User coach = null;
        if (coachId != null) {
            coach = userRepository.findById(coachId)
                .orElseThrow(() -> new ResourceNotFoundException("Coach not found"));
        }

        societyClass.setName(name);
        societyClass.setDayOfWeek(dayOfWeek);
        societyClass.setStartTime(startTime);
        societyClass.setEndTime(endTime);
        societyClass.setMaxStudents(maxStudents);
        societyClass.setCoach(coach);

        return classRepository.save(societyClass);
    }

    @Transactional
    public void deleteClass(UUID societyId, UUID sportId, UUID classId) {
        requireSportInSociety(societyId, sportId);

        SocietyClass societyClass = classRepository.findByIdAndDeletedFalse(classId)
            .orElseThrow(() -> new ResourceNotFoundException("Class not found"));

        if (!societyClass.getSocietySport().getId().equals(sportId)) {
            throw new BadRequestException("Class does not belong to this sport");
        }

        societyClass.setDeleted(true);
        classRepository.save(societyClass);
    }

    @Transactional(readOnly = true)
    public List<SocietyClass> getClassesForSport(UUID sportId) {
        return classRepository.findBySocietySportIdAndDeletedFalse(sportId);
    }

    @Transactional(readOnly = true)
    public int getClassEnrollmentCount(UUID classId) {
        SocietyClass societyClass = classRepository.findById(classId)
            .orElseThrow(() -> new ResourceNotFoundException("Class not found"));

        return (int) societyMemberRepository.findBySociety(societyClass.getSociety().getId())
            .stream()
            .filter(m -> m.getSocietySport().getId().equals(societyClass.getSocietySport().getId())
                && m.getStatus() != SocietyMember.Status.INACTIVE)
            .count();
    }

    // ── shapes ────────────────────────────────────────────────────────────

    /**
     * {@code sessionsAttended} counts every live mark including free trial ones;
     * {@code sessionsRemaining} nets off only the chargeable ones. They differ for
     * anyone who attended on a trial.
     */
    public record RosterRow(UUID memberId, UUID userId, String name, Integer age, String category,
                            String status, int sessionsGranted, int sessionsAttended,
                            int sessionsRemaining, boolean freeTrial, boolean presentToday,
                            String currentStage) {}

    public record MarkResult(UUID attendanceId, int sessionsRemaining, boolean created) {}

    public record GrantRow(UUID id, int sessions, String note, LocalDateTime at) {}

    public record AttendanceRow(UUID id, LocalDate date, boolean consumed, boolean voided) {}
}
