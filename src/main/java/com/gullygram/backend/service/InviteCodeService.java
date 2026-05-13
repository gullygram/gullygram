package com.gullygram.backend.service;

import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.InviteCode;
import com.gullygram.backend.entity.InviteCreditLedger;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.InviteCodeRepository;
import com.gullygram.backend.repository.InviteCreditLedgerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class InviteCodeService {

    private final InviteCodeRepository inviteCodeRepository;
    private final InviteCreditLedgerRepository ledgerRepository;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;

    /**
     * Returns the existing code for this user+circle, or creates one.
     * The code defaults to the user's alias; a numeric suffix is appended
     * on collision (alias → alias2 → alias3 …).
     */
    @Transactional
    public InviteCode getOrCreate(User user, UUID circleId) {
        return inviteCodeRepository.findByOwnerIdAndCircleId(user.getId(), circleId)
                .orElseGet(() -> {
                    Circle circle = circleRepository.findById(circleId)
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Circle not found"));

                    circleMemberRepository.findByCircleIdAndUserId(circleId, user.getId())
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                                    "You must be a circle member to generate an invite link"));

                    String base = deriveBase(user);
                    String code = uniqueCode(base);

                    InviteCode ic = InviteCode.builder()
                            .code(code)
                            .owner(user)
                            .circle(circle)
                            .build();
                    return inviteCodeRepository.save(ic);
                });
    }

    /**
     * Called on signup when a {@code ref} query param is present.
     * Idempotent — a second call for the same new-user/code pair is a no-op.
     * Only attributes if the new user is genuinely new to this code.
     */
    @Transactional
    public void attribute(String code, User newUser) {
        Optional<InviteCode> opt = inviteCodeRepository.findByCode(code);
        if (opt.isEmpty()) {
            log.warn("Attribution attempt with unknown invite code '{}'", code);
            return;
        }
        InviteCode ic = opt.get();

        // Don't credit self-referral
        if (ic.getOwner().getId().equals(newUser.getId())) return;

        // Idempotent
        if (ledgerRepository.existsByInviteCodeIdAndCreditedUserId(ic.getId(), newUser.getId())) return;

        ic.setSuccessfulInstalls(ic.getSuccessfulInstalls() + 1);
        inviteCodeRepository.save(ic);

        ledgerRepository.save(InviteCreditLedger.builder()
                .inviteCode(ic)
                .creditedUser(newUser)
                .build());

        log.info("Invite attributed: code={} inviter={} newUser={} total={}",
                code, ic.getOwner().getId(), newUser.getId(), ic.getSuccessfulInstalls());
    }

    /** Returns the number of unredeemed credits the user holds across all codes they own. */
    @Transactional(readOnly = true)
    public long availableCredits(UUID userId) {
        return ledgerRepository.countAvailableCredits(userId);
    }

    /** Looks up a code and returns the owner's circle id, or empty if code unknown. */
    @Transactional(readOnly = true)
    public Optional<InviteCode> resolve(String code) {
        return inviteCodeRepository.findByCode(code);
    }

    // ── helpers ──

    private String deriveBase(User user) {
        String alias = user.getProfile() != null ? user.getProfile().getAlias() : null;
        if (alias != null && !alias.isBlank()) {
            return alias.toLowerCase().replaceAll("[^a-z0-9]", "");
        }
        // Fall back to first 8 chars of UUID
        return user.getId().toString().replace("-", "").substring(0, 8);
    }

    private String uniqueCode(String base) {
        if (!inviteCodeRepository.existsByCode(base)) return base;
        int suffix = 2;
        while (inviteCodeRepository.existsByCode(base + suffix)) suffix++;
        return base + suffix;
    }

    // ── Response DTO (inner, no extra file needed) ──

    public record InviteStats(String code, String link, int successfulInstalls, long availableCredits) {}

    @Transactional
    public InviteStats getStats(User user, UUID circleId) {
        InviteCode ic = getOrCreate(user, circleId);
        long credits = availableCredits(user.getId());
        return new InviteStats(
                ic.getCode(),
                "https://gullygram.net/i/" + ic.getCode(),
                ic.getSuccessfulInstalls(),
                credits);
    }
}
