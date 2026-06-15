package com.gullygram.backend.service;

import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.GuardianInvite;
import com.gullygram.backend.entity.StudentSkillProfile;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.GuardianInviteRepository;
import com.gullygram.backend.repository.StudentSkillProfileRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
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
        for (CircleMember m : circleMemberRepository.findByUser(child)) {
            if (m.getRole() != CircleMember.CircleRole.MEMBER) continue;
            Circle c = m.getCircle();
            String stage = skillProfileRepository.findByCircleIdAndUserId(c.getId(), child.getId())
                    .map(StudentSkillProfile::getCurrentStage).orElse(null);
            batches.add(new ChildBatch(c.getId(), c.getName(),
                    m.getSubscriptionStatus() != null ? m.getSubscriptionStatus().name() : null, stage));
        }
        return new ChildSummary(child.getId(),
                profile != null ? profile.getAlias() : null,
                profile != null ? profile.getRealName() : null,
                child.getStreakCount() != null ? child.getStreakCount() : 0,
                batches);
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
    public record ChildSummary(UUID childId, String alias, String realName, int streak, List<ChildBatch> batches) {}
}
