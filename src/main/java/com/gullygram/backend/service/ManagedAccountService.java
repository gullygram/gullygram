package com.gullygram.backend.service;

import com.gullygram.backend.entity.GuardianInvite;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.GuardianInviteRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;

/**
 * Creates credential-less ("managed") accounts for people who don't use the
 * app — kids a coach adds to a batch, and students an admin puts on a society
 * roster. One definition of that shape lives here so both callers agree: if the
 * two drifted, the same person could end up with two differently-built accounts
 * and split attendance history.
 *
 * <p>A managed account has no email, phone, or password, so
 * {@link User#isManagedKid()} is true. {@code managedBy} points at the guardian
 * once one is known; until then a {@link GuardianInvite} code lets a parent
 * claim the person later.
 */
@Service
@RequiredArgsConstructor
public class ManagedAccountService {

    private static final SecureRandom RND = new SecureRandom();
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no ambiguous chars

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final GuardianInviteRepository guardianInviteRepository;

    /**
     * Create a login-less account for {@code realName}.
     *
     * @param managedBy the guardian, when already known (e.g. the parent who
     *                  submitted the enrollment request). Null when unknown, in
     *                  which case the caller should issue a guardian invite.
     */
    @Transactional
    public User createManagedAccount(String realName, User managedBy) {
        User account = userRepository.save(User.builder()
                .status(User.UserStatus.ACTIVE)
                .karmaScore(100)
                .accountType(User.AccountType.INDIVIDUAL)
                .emailVerified(true) // no email to verify
                .managedBy(managedBy)
                .build());

        userProfileRepository.save(UserProfile.builder()
                .user(account)
                .alias(generateUniqueAlias("kid"))
                .realName(realName.trim())
                .defaultRadiusKm(10)
                .build());

        return account;
    }

    /** Issue a claim code so a parent can link to this person later. */
    @Transactional
    public GuardianInvite createInvite(User account, String contact, User createdBy) {
        return guardianInviteRepository.save(GuardianInvite.builder()
                .childUser(account)
                .code(generateUniqueCode())
                .contact(contact)
                .createdBy(createdBy)
                .status(GuardianInvite.Status.PENDING)
                .build());
    }

    public String generateUniqueAlias(String seed) {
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
}
