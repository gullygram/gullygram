package com.gullygram.backend.service;

import com.gullygram.backend.config.AgeBandProperties;
import com.gullygram.backend.entity.FamilyMember;
import com.gullygram.backend.entity.SocietyMember;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.FamilyMemberRepository;
import com.gullygram.backend.repository.SocietyMemberProgressRepository;
import com.gullygram.backend.repository.SocietyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * The parent-facing progress view for one of their family members: levels,
 * sessions, streak and badges, grouped by society and sport.
 *
 * <p>Reached from the "My Family" card, so it resolves
 * {@code FamilyMember → managed_user_id → society_members}. A member the parent
 * added but never enrolled has no managed account and gets an empty result rather
 * than a screen of zeros — the caller renders that as "not enrolled yet".
 */
@Service
@RequiredArgsConstructor
public class ChildProgressService {

    private final FamilyMemberRepository familyMemberRepository;
    private final SocietyMemberRepository societyMemberRepository;
    private final SocietyMemberProgressRepository progressRepository;
    private final SocietyAttendanceService attendance;
    private final SocietyProgressService progressService;
    private final AgeBandProperties ageBands;

    @Transactional(readOnly = true)
    public ChildProgress forFamilyMember(UUID parentUserId, UUID familyMemberId) {
        FamilyMember family = familyMemberRepository.findById(familyMemberId)
            .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        if (!family.getUserId().equals(parentUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "That isn't your family member");
        }

        String category = ageBands.categoryFor(family.getAge());
        if (family.getManagedUserId() == null) {
            // Never approved onto a roster, so there is genuinely nothing to show.
            return new ChildProgress(family.getId(), family.getName(), family.getAge(),
                category, false, List.of());
        }

        LocalDate today = LocalDate.now();
        // Group by society so a child enrolled at two societies reads clearly.
        Map<UUID, SocietyGroup> bySociety = new LinkedHashMap<>();

        for (SocietyMember m : societyMemberRepository.findByUserId(family.getManagedUserId())) {
            if (m.getStatus() == SocietyMember.Status.INACTIVE) continue;

            var sport = m.getSocietySport();
            var society = sport.getSociety();
            if (society == null || Boolean.TRUE.equals(society.getDeleted())) continue;

            List<LocalDate> dates = attendance.attendedDates(sport.getId(), family.getManagedUserId());
            SocietyBadgeCalculator.Progress badges = attendance.progressFor(
                sport.getId(), family.getManagedUserId(), today);

            String stage = progressRepository.findBySocietyMemberId(m.getId())
                .map(p -> p.getCurrentStage()).orElse(null);
            List<String> ladder = progressService.ladder(sport.getId());
            int rungIndex = stage == null ? -1 : ladder.indexOf(stage);

            SportProgress sp = new SportProgress(
                m.getId(),
                sport.getId(),
                sport.getName(),
                sport.getLogoUrl(),
                m.getStatus().name(),
                stage,
                rungIndex >= 0 ? rungIndex + 1 : null,
                ladder,
                rungIndex >= 0 && rungIndex + 1 < ladder.size() ? ladder.get(rungIndex + 1) : null,
                progressService.reachedAt(m.getId(), stage),
                badges.sessionsAttended(),
                attendance.balanceOf(m),
                badges.streakWeeks(),
                badges.nextMilestone(),
                badges.badges(),
                // Newest first, capped: the parent view shows a recent month, not
                // a full audit trail.
                dates.stream().limit(60).toList()
            );

            bySociety.computeIfAbsent(society.getId(),
                    k -> new SocietyGroup(society.getId(), society.getName(), new ArrayList<>()))
                .sports().add(sp);
        }

        List<SocietyGroup> groups = new ArrayList<>(bySociety.values());
        for (SocietyGroup g : groups) {
            g.sports().sort(Comparator.comparing(SportProgress::sportName));
        }
        groups.sort(Comparator.comparing(SocietyGroup::societyName));

        return new ChildProgress(family.getId(), family.getName(), family.getAge(),
            category, !groups.isEmpty(), groups);
    }

    public record SportProgress(
        UUID memberId,
        UUID societySportId,
        String sportName,
        String sportLogoUrl,
        String membershipStatus,
        String currentStage,
        Integer rung,
        List<String> ladder,
        String nextStage,
        LocalDateTime stageReachedAt,
        int sessionsAttended,
        int sessionsRemaining,
        int streakWeeks,
        Integer nextMilestone,
        List<SocietyBadgeCalculator.Badge> badges,
        List<LocalDate> recentAttendance
    ) {}

    public record SocietyGroup(UUID societyId, String societyName, List<SportProgress> sports) {}

    public record ChildProgress(UUID familyMemberId, String name, Integer age, String category,
                                boolean enrolled, List<SocietyGroup> societies) {}
}
