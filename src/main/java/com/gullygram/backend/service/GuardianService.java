package com.gullygram.backend.service;

import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.GuardianInvite;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.StudentSkill;
import com.gullygram.backend.entity.StudentSkillProfile;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.repository.GuardianInviteRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.StudentSkillProfileRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Managed children (kids who don't use the app). A coach creates a kid in their
 * batch and shares a code; a parent links via that code and then tracks the kid.
 */
@Service
@RequiredArgsConstructor
public class GuardianService {

    private static final SecureRandom RND = new SecureRandom();
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no ambiguous chars

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final GuardianInviteRepository guardianInviteRepository;
    private final StudentSkillProfileRepository skillProfileRepository;
    private final HuddleParticipantRepository huddleParticipantRepository;
    private final HuddleRepository huddleRepository;

    /** Coach (circle OWNER/ADMIN) creates a managed kid in the batch and gets a link code. */
    @Transactional
    public AddChildResult addManagedChild(User coach, UUID circleId, String realName, String contact) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Circle not found"));
        requireOperator(circleId, coach);
        if (realName == null || realName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Child name is required");
        }

        User child = userRepository.save(User.builder()
                .status(User.UserStatus.ACTIVE)
                .karmaScore(100)
                .accountType(User.AccountType.INDIVIDUAL)
                .emailVerified(true) // no email to verify
                .build());

        userProfileRepository.save(UserProfile.builder()
                .user(child)
                .alias(generateUniqueAlias("kid"))
                .realName(realName.trim())
                .defaultRadiusKm(10)
                .build());

        circleMemberRepository.save(CircleMember.builder()
                .circle(circle)
                .user(child)
                .role(CircleMember.CircleRole.MEMBER)
                .subscriptionStatus(circle.isPaid()
                        ? CircleMember.SubscriptionStatus.TRIAL
                        : CircleMember.SubscriptionStatus.FREE)
                .build());

        GuardianInvite invite = guardianInviteRepository.save(GuardianInvite.builder()
                .childUser(child)
                .code(generateUniqueCode())
                .contact(contact)
                .createdBy(coach)
                .status(GuardianInvite.Status.PENDING)
                .build());

        return new AddChildResult(child.getId(), realName.trim(), invite.getCode());
    }

    /** Parent links to a child via the coach's code. */
    @Transactional
    public ChildSummary linkChild(User parent, String code) {
        GuardianInvite invite = guardianInviteRepository.findByCode(code == null ? "" : code.trim().toUpperCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid code"));
        if (invite.getStatus() == GuardianInvite.Status.LINKED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This child is already linked");
        }
        User child = invite.getChildUser();
        child.setManagedBy(parent);
        userRepository.save(child);
        invite.setStatus(GuardianInvite.Status.LINKED);
        guardianInviteRepository.save(invite);
        return toSummary(child);
    }

    @Transactional(readOnly = true)
    public List<ChildSummary> getMyChildren(User parent) {
        return userRepository.findByManagedById(parent.getId()).stream()
                .map(this::toSummary)
                .collect(Collectors.toList());
    }

    /**
     * Managed kids the caller coaches (members of any batch the caller owns/admins),
     * deduplicated to ONE profile per kid — so a multi-sport kid is enrolled once and
     * reused across batches rather than re-created. Used by the "add an existing kid"
     * picker.
     */
    @Transactional(readOnly = true)
    public List<CoachedChild> getCoachedChildren(User coach) {
        // Batches the coach operates.
        List<Circle> operated = circleMemberRepository.findByUser(coach).stream()
                .filter(m -> m.getRole() == CircleMember.CircleRole.OWNER || m.getRole() == CircleMember.CircleRole.ADMIN)
                .map(CircleMember::getCircle)
                .collect(Collectors.toList());

        Map<UUID, CoachedChild> byKid = new LinkedHashMap<>();
        for (Circle c : operated) {
            for (CircleMember m : circleMemberRepository.findByCircleId(c.getId())) {
                User u = m.getUser();
                if (m.getRole() != CircleMember.CircleRole.MEMBER || u == null || !u.isManagedKid()) continue;
                CoachedChild cc = byKid.computeIfAbsent(u.getId(), k -> new CoachedChild(
                        u.getId(),
                        u.getProfile() != null ? u.getProfile().getAlias() : null,
                        u.getProfile() != null ? u.getProfile().getRealName() : null,
                        new ArrayList<>()));
                cc.batchIds().add(c.getId());
            }
        }
        return new ArrayList<>(byKid.values());
    }

    /** Enroll an EXISTING managed kid the coach already coaches into another batch (no new profile/code). */
    @Transactional
    public ChildSummary enrollExistingChild(User coach, UUID circleId, UUID childId) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Batch not found"));
        requireOperator(circleId, coach);
        User child = userRepository.findById(childId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Child not found"));
        if (!child.isManagedKid()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a managed child");
        }
        // The coach may only enroll a kid they already coach in one of their batches.
        boolean coaches = getCoachedChildren(coach).stream().anyMatch(c -> c.childId().equals(childId));
        if (!coaches) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You don't coach this child");
        }
        if (circleMemberRepository.findByCircleIdAndUserId(circleId, childId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already in this batch");
        }
        circleMemberRepository.save(CircleMember.builder()
                .circle(circle)
                .user(child)
                .role(CircleMember.CircleRole.MEMBER)
                .subscriptionStatus(circle.isPaid()
                        ? CircleMember.SubscriptionStatus.TRIAL
                        : CircleMember.SubscriptionStatus.FREE)
                .build());
        return toSummary(child);
    }

    /** Full per-kid detail for the parent: each batch's stage, skill bars and attendance. */
    @Transactional(readOnly = true)
    public ChildDetail getChildDetail(User parent, UUID childId) {
        User child = userRepository.findById(childId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Child not found"));
        if (child.getManagedBy() == null || !child.getManagedBy().getId().equals(parent.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your child");
        }

        // Attendance: count checked-in sessions per batch in one pass.
        Map<UUID, Integer> attendedByCircle = new java.util.HashMap<>();
        for (HuddleParticipant p : huddleParticipantRepository.findByUser(child)) {
            if (!Boolean.TRUE.equals(p.getCheckedIn())) continue;
            if (p.getHuddle() == null || p.getHuddle().getCircle() == null) continue;
            UUID cid = p.getHuddle().getCircle().getId();
            attendedByCircle.merge(cid, 1, Integer::sum);
        }

        List<ChildBatchDetail> batches = new ArrayList<>();
        for (CircleMember m : circleMemberRepository.findByUser(child)) {
            if (m.getRole() != CircleMember.CircleRole.MEMBER) continue;
            Circle c = m.getCircle();
            StudentSkillProfile profile = skillProfileRepository.findByCircleIdAndUserId(c.getId(), child.getId()).orElse(null);
            List<ChildSkill> skills = new ArrayList<>();
            if (profile != null) {
                for (StudentSkill s : profile.getSkills()) {
                    skills.add(new ChildSkill(s.getSkillName(),
                            s.getLevel() != null ? s.getLevel() : 0,
                            s.getProgressPct() != null ? s.getProgressPct() : 0));
                }
            }
            Huddle next = nextSession(c.getId(), LocalDateTime.now());
            batches.add(new ChildBatchDetail(
                    c.getId(), c.getName(),
                    m.getSubscriptionStatus() != null ? m.getSubscriptionStatus().name() : null,
                    profile != null ? profile.getCurrentStage() : null,
                    skills,
                    attendedByCircle.getOrDefault(c.getId(), 0),
                    next != null ? next.getStartTime() : null));
        }

        var prof = child.getProfile();
        return new ChildDetail(child.getId(),
                prof != null ? prof.getAlias() : null,
                prof != null ? prof.getRealName() : null,
                child.getStreakCount() != null ? child.getStreakCount() : 0,
                batches);
    }

    // ── helpers ──

    private void requireOperator(UUID circleId, User caller) {
        CircleMember m = circleMemberRepository.findByCircleIdAndUserId(circleId, caller.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member of this circle"));
        if (m.getRole() != CircleMember.CircleRole.OWNER && m.getRole() != CircleMember.CircleRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner or an admin can add a child");
        }
    }

    private ChildSummary toSummary(User child) {
        var profile = child.getProfile();
        List<ChildBatch> batches = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        String nextBatch = null;
        LocalDateTime nextTime = null;
        for (CircleMember m : circleMemberRepository.findByUser(child)) {
            if (m.getRole() != CircleMember.CircleRole.MEMBER) continue;
            Circle c = m.getCircle();
            String stage = skillProfileRepository.findByCircleIdAndUserId(c.getId(), child.getId())
                    .map(StudentSkillProfile::getCurrentStage).orElse(null);
            batches.add(new ChildBatch(c.getId(), c.getName(),
                    m.getSubscriptionStatus() != null ? m.getSubscriptionStatus().name() : null, stage));
            Huddle next = nextSession(c.getId(), now);
            if (next != null && (nextTime == null || next.getStartTime().isBefore(nextTime))) {
                nextTime = next.getStartTime();
                nextBatch = c.getName();
            }
        }
        return new ChildSummary(child.getId(),
                profile != null ? profile.getAlias() : null,
                profile != null ? profile.getRealName() : null,
                child.getStreakCount() != null ? child.getStreakCount() : 0,
                batches, nextBatch, nextTime);
    }

    /** Soonest upcoming OPEN session for a batch, or null. */
    private Huddle nextSession(UUID circleId, LocalDateTime after) {
        List<Huddle> upcoming = huddleRepository.findUpcomingForCircle(circleId, after);
        return upcoming.isEmpty() ? null : upcoming.get(0);
    }

    private String generateUniqueAlias(String seed) {
        String candidate;
        do {
            candidate = seed + (RND.nextInt(900000) + 100000);
        } while (userProfileRepository.existsByAlias(candidate));
        return candidate;
    }

    private String generateUniqueCode() {
        String code;
        do {
            StringBuilder sb = new StringBuilder(6);
            for (int i = 0; i < 6; i++) sb.append(CODE_ALPHABET.charAt(RND.nextInt(CODE_ALPHABET.length())));
            code = sb.toString();
        } while (guardianInviteRepository.findByCode(code).isPresent());
        return code;
    }

    // ── response records ──
    public record AddChildResult(UUID childId, String realName, String code) {}
    public record ChildBatch(UUID circleId, String batchName, String feeStatus, String stage) {}
    public record ChildSummary(UUID childId, String alias, String realName, int streak, List<ChildBatch> batches,
                               String nextSessionBatch, LocalDateTime nextSessionTime) {}
    public record CoachedChild(UUID childId, String alias, String realName, List<UUID> batchIds) {}
    public record ChildSkill(String skillName, int level, int progressPct) {}
    public record ChildBatchDetail(UUID circleId, String batchName, String feeStatus, String stage,
                                   List<ChildSkill> skills, int attendedSessions, LocalDateTime nextSessionTime) {}
    public record ChildDetail(UUID childId, String alias, String realName, int streak, List<ChildBatchDetail> batches) {}
}
