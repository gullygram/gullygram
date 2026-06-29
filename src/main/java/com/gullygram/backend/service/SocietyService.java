package com.gullygram.backend.service;

import com.gullygram.backend.entity.Academy;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.Facility;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.AcademyRepository;
import com.gullygram.backend.repository.AcademyStaffRepository;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.FacilityRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * "My Society" umbrella. A society is an {@link Academy}: it owns the coaches,
 * the child + adult classes (batches, tagged by audience), and — via a home
 * community circle — the residents and the bookable facilities. This service
 * assembles the resident-facing home from those existing pieces.
 */
@Service
@RequiredArgsConstructor
public class SocietyService {

    private final AcademyRepository academyRepository;
    private final AcademyStaffRepository staffRepository;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final FacilityRepository facilityRepository;
    private final HuddleRepository huddleRepository;
    private final HuddleParticipantRepository huddleParticipantRepository;
    private final UserRepository userRepository;
    private final FacilityService facilityService;
    private final com.gullygram.backend.repository.FacilityBookingRepository facilityBookingRepository;
    private final AuditService auditService;
    private final AcademyService academyService;

    /** One-tap "Add your society": creates the umbrella (Academy), names it, bootstraps its community circle. */
    @Transactional
    public SocietyBrief createSociety(User owner, String name, String category, Double lat, Double lon, String bannerUrl) {
        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Society name is required");
        }
        com.gullygram.backend.dto.request.CreateAcademyRequest req = new com.gullygram.backend.dto.request.CreateAcademyRequest();
        req.setName(name.trim());
        req.setCategory(category != null ? category : "Multi-sport");
        req.setLat(lat);
        req.setLon(lon);
        req.setBannerUrl(bannerUrl);
        var created = academyService.createAcademy(owner, req);
        Academy academy = academyRepository.findById(created.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Society create failed"));
        academy.setSocietyName(name.trim());
        academy.setSocietyBannerUrl(bannerUrl);
        academyRepository.save(academy);
        ensureHomeCircle(academy);
        return new SocietyBrief(academy.getId(), name.trim(), bannerUrl);
    }

    @Transactional
    public SocietyHome getHome(UUID societyId, User viewer) {
        Academy society = academyRepository.findById(societyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Society not found"));
        Circle home = ensureHomeCircle(society);

        List<Circle> batches = circleRepository.findByAcademyId(societyId);

        // A parent is a resident of the society their managed kid trains in.
        Set<UUID> myKidIds = new HashSet<>();
        userRepository.findByManagedById(viewer.getId()).forEach(k -> myKidIds.add(k.getId()));
        boolean residentViaKid = false;

        // ── classes split by audience ──
        List<ClassCard> child = new ArrayList<>();
        List<ClassCard> adult = new ArrayList<>();
        Set<UUID> playerIds = new HashSet<>();
        LocalDateTime now = LocalDateTime.now();
        for (Circle b : batches) {
            String aud = b.getAudience() == null ? "KIDS" : b.getAudience();
            int members = 0;
            for (CircleMember m : circleMemberRepository.findByCircleId(b.getId())) {
                if (m.getRole() == CircleMember.CircleRole.MEMBER && m.getUser() != null) {
                    members++;
                    playerIds.add(m.getUser().getId());
                    if (myKidIds.contains(m.getUser().getId())) residentViaKid = true;
                }
            }
            ClassCard card = toClassCard(b, aud, members, now);
            if ("ADULTS".equals(aud)) adult.add(card); else child.add(card);
        }
        // residents in the society community circle also count as active players
        for (CircleMember m : circleMemberRepository.findByCircleId(home.getId())) {
            if (m.getRole() == CircleMember.CircleRole.MEMBER && m.getUser() != null) playerIds.add(m.getUser().getId());
        }

        // ── facilities on the society's home circle ──
        List<FacilityCard> facilities = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (Facility f : facilityRepository.findByCircleId(home.getId())) {
            facilities.add(toFacilityCard(f, today, now));
        }

        // ── today's sessions across the whole society (the coach roster entry) ──
        List<UUID> circleIds = new ArrayList<>();
        for (Circle b : batches) circleIds.add(b.getId());
        circleIds.add(home.getId());
        LocalDateTime from = today.atStartOfDay();
        LocalDateTime to = from.plusDays(1);
        List<TodaySession> todays = new ArrayList<>();
        for (Huddle h : huddleRepository.findByCirclesAndStartBetween(circleIds, from, to)) {
            long present = huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(h.getId());
            long total = circleMemberRepository.findByCircleId(h.getCircle().getId()).stream()
                    .filter(m -> m.getRole() == CircleMember.CircleRole.MEMBER).count();
            todays.add(new TodaySession(h.getId(), h.getTitle(),
                    h.getCircle().getName(), h.getStartTime(), (int) present, (int) total));
        }

        boolean isOperator = society.getOwner() != null && society.getOwner().getId().equals(viewer.getId())
                || staffRepository.findByAcademyIdAndUserId(societyId, viewer.getId()).isPresent();
        boolean isResident = isOperator || residentViaKid
                || circleMemberRepository.findByCircleIdAndUserId(home.getId(), viewer.getId()).isPresent()
                || batches.stream().anyMatch(b -> circleMemberRepository.findByCircleIdAndUserId(b.getId(), viewer.getId()).isPresent());

        String societyName = society.getSocietyName() != null && !society.getSocietyName().isBlank()
                ? society.getSocietyName() : society.getName();
        String banner = society.getSocietyBannerUrl() != null && !society.getSocietyBannerUrl().isBlank()
                ? society.getSocietyBannerUrl() : society.getBannerUrl();

        return new SocietyHome(
                society.getId(), societyName, society.getName(), banner,
                home.getId(), playerIds.size(), todays.size(),
                facilities, child, adult, todays,
                isOperator, isResident);
    }

    /** Operator sets the residential society's display name + banner. */
    @Transactional
    public void updateSociety(UUID societyId, User caller, String societyName, String societyBannerUrl) {
        Academy society = academyRepository.findById(societyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Society not found"));
        boolean isOperator = society.getOwner() != null && society.getOwner().getId().equals(caller.getId())
                || staffRepository.findByAcademyIdAndUserId(societyId, caller.getId()).isPresent();
        if (!isOperator) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the society operator can edit this");
        if (societyName != null) society.setSocietyName(societyName.trim());
        if (societyBannerUrl != null) society.setSocietyBannerUrl(societyBannerUrl.trim());
        academyRepository.save(society);
    }

    /** Societies the viewer belongs to (as resident or staff) — powers the default landing + switcher. */
    @Transactional(readOnly = true)
    public List<SocietyBrief> getMySocieties(User viewer) {
        java.util.LinkedHashMap<UUID, Academy> byId = new java.util.LinkedHashMap<>();
        staffRepository.findByUserId(viewer.getId())
                .forEach(s -> { if (s.getAcademy() != null) byId.put(s.getAcademy().getId(), s.getAcademy()); });
        for (CircleMember m : circleMemberRepository.findByUser(viewer)) {
            Circle c = m.getCircle();
            if (c == null) continue;
            if (c.getAcademy() != null) byId.put(c.getAcademy().getId(), c.getAcademy());
            academyRepository.findByHomeCircleId(c.getId()).ifPresent(a -> byId.put(a.getId(), a));
        }
        // Parents: the society their managed kid trains in.
        for (User kid : userRepository.findByManagedById(viewer.getId())) {
            for (CircleMember m : circleMemberRepository.findByUser(kid)) {
                if (m.getCircle() != null && m.getCircle().getAcademy() != null) {
                    byId.put(m.getCircle().getAcademy().getId(), m.getCircle().getAcademy());
                }
            }
        }
        List<SocietyBrief> out = new ArrayList<>();
        byId.values().forEach(a -> out.add(new SocietyBrief(a.getId(), a.getName(), a.getBannerUrl())));
        return out;
    }

    /** Operator analytics: attendance %, venue/coach utilization, cancelled/rescheduled counts. */
    @Transactional(readOnly = true)
    public Analytics getAnalytics(UUID societyId, User viewer) {
        Academy society = academyRepository.findById(societyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Society not found"));
        boolean isOperator = society.getOwner() != null && society.getOwner().getId().equals(viewer.getId())
                || staffRepository.findByAcademyIdAndUserId(societyId, viewer.getId()).isPresent();
        if (!isOperator) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Operators only");

        List<Circle> batches = circleRepository.findByAcademyId(societyId);
        long joined = 0, present = 0;
        int cancelled = 0;
        java.util.Map<String, Integer> coachSessions = new java.util.LinkedHashMap<>();
        for (Circle b : batches) {
            for (Huddle h : huddleRepository.findByCircleId(b.getId())) {
                if (h.getStatus() == Huddle.HuddleStatus.CANCELLED) { cancelled++; continue; }
                String coach = h.getCreator() != null && h.getCreator().getProfile() != null
                        ? (h.getCreator().getProfile().getRealName() != null ? h.getCreator().getProfile().getRealName() : h.getCreator().getProfile().getAlias())
                        : "Coach";
                coachSessions.merge(coach, 1, Integer::sum);
                for (var p : huddleParticipantRepository.findByHuddleId(h.getId())) {
                    if (p.getStatus() == com.gullygram.backend.entity.HuddleParticipant.ParticipantStatus.JOINED) {
                        joined++;
                        if (Boolean.TRUE.equals(p.getCheckedIn())) present++;
                    }
                }
            }
        }
        int attendancePct = joined == 0 ? 0 : (int) Math.round(100.0 * present / joined);

        // Venue utilization over the last 7 days: booked slots / total available slots.
        int venuePct = 0;
        if (society.getHomeCircleId() != null) {
            List<Facility> facs = facilityRepository.findByCircleId(society.getHomeCircleId());
            if (!facs.isEmpty()) {
                // Forward-looking: how booked the courts are over the next 7 days.
                LocalDateTime from = LocalDate.now().atStartOfDay();
                LocalDateTime to = from.plusDays(7);
                List<UUID> facIds = facs.stream().map(Facility::getId).collect(java.util.stream.Collectors.toList());
                long booked = facilityBookingRepository.findBookedForFacilities(facIds, from, to).size();
                long totalSlots = 0;
                for (Facility f : facs) totalSlots += slotsPerDay(f) * 7L;
                venuePct = totalSlots == 0 ? 0 : (int) Math.round(100.0 * booked / totalSlots);
            }
        }

        List<CoachUtil> coaches = coachSessions.entrySet().stream()
                .map(e -> new CoachUtil(e.getKey(), e.getValue()))
                .sorted((a, c) -> Integer.compare(c.sessions(), a.sessions()))
                .collect(java.util.stream.Collectors.toList());
        int rescheduled = (int) auditService.count(societyId, "CLASS_RESCHEDULE");

        return new Analytics(attendancePct, venuePct, cancelled, rescheduled, coaches);
    }

    private long slotsPerDay(Facility f) {
        try {
            int open = Integer.parseInt(f.getOpenTime().substring(0, 2));
            int close = Integer.parseInt(f.getCloseTime().substring(0, 2));
            int mins = f.getSlotMinutes() != null && f.getSlotMinutes() > 0 ? f.getSlotMinutes() : 60;
            return Math.max(0, (close - open) * 60L / mins);
        } catch (Exception e) { return 0; }
    }

    @Transactional(readOnly = true)
    public List<AuditService.AuditEntry> getAuditTrail(UUID societyId, User viewer) {
        academyRepository.findById(societyId)
                .filter(a -> a.getOwner() != null && a.getOwner().getId().equals(viewer.getId())
                        || staffRepository.findByAcademyIdAndUserId(societyId, viewer.getId()).isPresent())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Operators only"));
        return auditService.recent(societyId, 50);
    }

    public record Analytics(int attendancePercent, int venueUtilizationPercent, int cancelledClasses,
                            int rescheduledClasses, List<CoachUtil> coaches) {}
    public record CoachUtil(String coach, int sessions) {}

    /** Bootstraps a society's community circle on first access (idempotent). */
    @Transactional
    public Circle ensureHomeCircle(Academy society) {
        if (society.getHomeCircleId() != null) {
            return circleRepository.findById(society.getHomeCircleId()).orElse(null);
        }
        Circle home = circleRepository.save(Circle.builder()
                .name(society.getName() + " · Community")
                .description("The community circle for " + society.getName())
                .isPublic(true)
                .audience("ALL")
                .createdBy(society.getOwner())
                .lat(society.getLat())
                .lon(society.getLon())
                .build());
        circleMemberRepository.save(CircleMember.builder()
                .circle(home).user(society.getOwner())
                .role(CircleMember.CircleRole.OWNER)
                .subscriptionStatus(CircleMember.SubscriptionStatus.FREE)
                .build());
        society.setHomeCircleId(home.getId());
        academyRepository.save(society);
        return home;
    }

    private ClassCard toClassCard(Circle b, String audience, int members, LocalDateTime now) {
        var owner = b.getCreatedBy();
        String coach = owner != null && owner.getProfile() != null
                ? (owner.getProfile().getRealName() != null ? owner.getProfile().getRealName() : owner.getProfile().getAlias())
                : "Coach";
        List<Huddle> up = huddleRepository.findUpcomingForCircle(b.getId(), now);
        LocalDateTime next = up.isEmpty() ? null : up.get(0).getStartTime();
        return new ClassCard(b.getId(), b.getName(), audience, coach, members, next,
                b.getPricePerMonth() != null ? b.getPricePerMonth().intValue() : 0);
    }

    private FacilityCard toFacilityCard(Facility f, LocalDate today, LocalDateTime now) {
        boolean availableNow = false;
        LocalDateTime nextSlot = null;
        try {
            for (FacilityService.Slot s : facilityService.getAvailability(f.getId(), today).slots()) {
                if (s.booked()) continue;
                if (!s.start().isAfter(now) && s.end().isAfter(now)) availableNow = true;
                if (s.start().isAfter(now) && nextSlot == null) nextSlot = s.start();
            }
        } catch (Exception ignored) {}
        return new FacilityCard(f.getId(), f.getName(), f.getType(), availableNow, nextSlot);
    }

    // ── response records ──
    public record SocietyHome(UUID societyId, String name, String programName, String bannerUrl, UUID homeCircleId,
                              int activePlayers, int activitiesToday,
                              List<FacilityCard> facilities, List<ClassCard> childClasses,
                              List<ClassCard> adultClasses, List<TodaySession> todaySessions,
                              boolean isOperator, boolean isResident) {}
    public record FacilityCard(UUID id, String name, String type, boolean availableNow, LocalDateTime nextSlot) {}
    public record ClassCard(UUID circleId, String name, String audience, String coach, int members,
                            LocalDateTime nextSession, int pricePerMonth) {}
    public record TodaySession(UUID huddleId, String title, String batchName, LocalDateTime startTime, int present, int total) {}
    public record SocietyBrief(UUID id, String name, String bannerUrl) {}
}
