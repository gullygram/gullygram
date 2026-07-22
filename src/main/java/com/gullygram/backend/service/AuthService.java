package com.gullygram.backend.service;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import com.gullygram.backend.dto.request.*;
import com.gullygram.backend.dto.response.AuthResponse;
import com.gullygram.backend.entity.LoginOtp;
import com.gullygram.backend.entity.OtpVerification;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.exception.UnauthorizedException;
import com.gullygram.backend.repository.LoginOtpRepository;
import com.gullygram.backend.repository.OtpVerificationRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Random;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final OtpVerificationRepository otpVerificationRepository;
    private final LoginOtpRepository loginOtpRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final EmailService emailService;

    @Value("${app.otp.expiration-minutes}")
    private int otpExpirationMinutes;

    @Value("${app.otp.length}")
    private int otpLength;

    @Value("${app.email.verification-expiry-hours:24}")
    private int verificationExpiryHours;

    @Value("${app.email.reset-expiry-minutes:15}")
    private int resetExpiryMinutes;

    // Comma-separated emails that are always platform admins (admins never self-signup).
    @Value("${app.admin-emails:gullygram@gmail.com}")
    private String adminEmails;

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        String email = StringUtils.hasText(request.getEmail()) ? request.getEmail().trim().toLowerCase() : null;
        String phone = StringUtils.hasText(request.getPhone()) ? request.getPhone().trim() : null;

        if (email == null && phone == null) {
            throw new BadRequestException("Either email or phone is required");
        }

        if (!StringUtils.hasText(request.getPassword())) {
            throw new BadRequestException("Password is required for signup");
        }

        if (email != null && userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email already registered");
        }

        if (phone != null && userRepository.existsByPhone(phone)) {
            throw new BadRequestException("Phone already registered");
        }

        // Alias is never asked at signup — always auto-generated from the email
        // (or real name for phone-only signups). Users can rename it later.
        String alias = generateUniqueAlias(email != null
            ? email.substring(0, email.indexOf('@'))
            : request.getRealName());

        String verificationToken = email != null ? UUID.randomUUID().toString() : null;
        LocalDateTime verificationExpiresAt = email != null
            ? LocalDateTime.now().plusHours(verificationExpiryHours)
            : null;

        User user = User.builder()
            .email(email)
            .phone(phone)
            .passwordHash(passwordEncoder.encode(request.getPassword()))
            .status(User.UserStatus.ACTIVE)
            .karmaScore(100)
            .accountType(
                "COMPANY".equalsIgnoreCase(request.getAccountType())
                ? User.AccountType.COMPANY
                : User.AccountType.INDIVIDUAL
            )
            .role(resolveSignupRole(request.getRole(), email))
            .marketingCategory(request.getMarketingCategory())
            .emailVerified(email == null)
            .emailVerificationToken(verificationToken)
            .emailVerificationExpiresAt(verificationExpiresAt)
            .build();

        user = userRepository.save(user);

        UserProfile profile = UserProfile.builder()
            .user(user)
            .alias(alias)
            .realName(request.getRealName())
            .defaultRadiusKm(10)
            .build();

        userProfileRepository.save(profile);

        if (email != null && verificationToken != null) {
            try {
                emailService.sendVerificationEmail(email, verificationToken);
            } catch (Exception e) {
                log.error("Verification email failed for {}, user can resend later", email, e);
            }
        }

        String token = jwtUtil.generateToken(user.getId(), user.getRole());

        return AuthResponse.builder()
            .accessToken(token)
            .userId(user.getId())
            .role(user.getRole().name())
            .alias(profile.getAlias())
            .profileComplete(StringUtils.hasText(profile.getRealName()))
            .emailVerified(user.getEmailVerified())
            .build();
    }

    @Transactional
    public void verifyEmail(String token) {
        if (!StringUtils.hasText(token)) {
            throw new BadRequestException("Verification token is required");
        }

        User user = userRepository.findByEmailVerificationToken(token)
            .orElseThrow(() -> new BadRequestException("Invalid or expired verification link"));

        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            return;
        }

        if (user.getEmailVerificationExpiresAt() == null
                || user.getEmailVerificationExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("This verification link has expired. Please request a new one.");
        }

        user.setEmailVerified(true);
        user.setEmailVerificationToken(null);
        user.setEmailVerificationExpiresAt(null);
        userRepository.save(user);

        log.info("Email verified for user {}", user.getId());
    }

    @Transactional
    public void resendVerificationEmail(String email) {
        if (!StringUtils.hasText(email)) {
            throw new BadRequestException("Email is required");
        }

        String normalizedEmail = email.trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail)
            .orElseThrow(() -> new BadRequestException("No account found with this email"));

        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            throw new BadRequestException("This email is already verified");
        }

        String newToken = UUID.randomUUID().toString();
        user.setEmailVerificationToken(newToken);
        user.setEmailVerificationExpiresAt(LocalDateTime.now().plusHours(verificationExpiryHours));
        userRepository.save(user);

        emailService.sendVerificationEmail(normalizedEmail, newToken);
    }

    /**
     * Login: validate email/phone + password and issue a JWT directly. A correct
     * password logs the user straight in — no email-OTP second factor. The
     * long-lived JWT (see {@code app.jwt.expiration-ms}) keeps them signed in.
     */
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = StringUtils.hasText(request.getEmail()) ? request.getEmail().trim().toLowerCase() : null;
        String phone = StringUtils.hasText(request.getPhone()) ? request.getPhone().trim() : null;

        if (email == null && phone == null) {
            throw new BadRequestException("Either email or phone is required");
        }

        User user;
        if (email != null) {
            user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials"));
        } else {
            user = userRepository.findByPhone(phone)
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials"));
        }

        if (user.getPasswordHash() == null ||
            !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid credentials");
        }

        assertLoginAllowed(user);
        applyAdminEmailPromotion(user);

        UserProfile profile = userProfileRepository.findById(user.getId())
            .orElseThrow(() -> new BadRequestException("Profile not found"));

        String token = jwtUtil.generateToken(user.getId(), user.getRole());

        return AuthResponse.builder()
            .accessToken(token)
            .userId(user.getId())
            .role(user.getRole().name())
            .alias(profile.getAlias())
            .profileComplete(StringUtils.hasText(profile.getRealName()))
            .emailVerified(user.getEmailVerified() != null && user.getEmailVerified())
            .build();
    }

    /** True when the email is on the configured platform-admin list. */
    private boolean isAdminEmail(String email) {
        if (!StringUtils.hasText(email) || !StringUtils.hasText(adminEmails)) {
            return false;
        }
        for (String admin : adminEmails.split(",")) {
            if (admin.trim().equalsIgnoreCase(email.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Public signup is USER-only: coach accounts are provisioned by admins (see
     * AdminController role management) and shared with the coach, and ADMIN is
     * never self-signup. Exception: accounts created with a configured admin
     * email are always ADMIN. Re-add COACH here if self-serve coach signup
     * returns.
     */
    private User.Role resolveSignupRole(String requested, String email) {
        if (isAdminEmail(email)) {
            return User.Role.ADMIN;
        }
        if (!StringUtils.hasText(requested) || "USER".equalsIgnoreCase(requested.trim())) {
            return User.Role.USER;
        }
        throw new BadRequestException("Only USER signup is available");
    }

    /** Auto-promote admin-email accounts on login — the rule may postdate the account. */
    private void applyAdminEmailPromotion(User user) {
        if (user.getRole() != User.Role.ADMIN && isAdminEmail(user.getEmail())) {
            user.setRole(User.Role.ADMIN);
            userRepository.save(user);
        }
    }

    /** Blocks sign-in for accounts that have been deleted or suspended, across every login path. */
    private void assertLoginAllowed(User user) {
        if (user.getStatus() == User.UserStatus.DELETED) {
            throw new UnauthorizedException("This account has been deleted");
        }
        if (user.getStatus() == User.UserStatus.SUSPENDED) {
            throw new UnauthorizedException("This account has been suspended");
        }
    }

    /**
     * Step 2 of 2FA login: validate OTP, return JWT.
     */
    @Transactional
    public AuthResponse verifyLoginOtp(LoginOtpVerifyRequest request) {
        LoginOtp otp = loginOtpRepository
            .findTopByUserIdAndVerifiedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                request.getUserId(), LocalDateTime.now()
            )
            .orElseThrow(() -> new BadRequestException("Invalid or expired OTP"));

        if (!otp.getOtpCode().equals(request.getOtpCode())) {
            throw new BadRequestException("Invalid OTP code");
        }

        otp.setVerified(true);
        otp.setVerifiedAt(LocalDateTime.now());
        loginOtpRepository.save(otp);

        User user = userRepository.findById(request.getUserId())
            .orElseThrow(() -> new UnauthorizedException("User not found"));

        assertLoginAllowed(user);
        applyAdminEmailPromotion(user);

        UserProfile profile = userProfileRepository.findById(user.getId())
            .orElseThrow(() -> new BadRequestException("Profile not found"));

        String token = jwtUtil.generateToken(user.getId(), user.getRole());

        return AuthResponse.builder()
            .accessToken(token)
            .userId(user.getId())
            .role(user.getRole().name())
            .alias(profile.getAlias())
            .profileComplete(StringUtils.hasText(profile.getRealName()))
            .emailVerified(user.getEmailVerified() != null && user.getEmailVerified())
            .build();
    }

    /**
     * Firebase Phone Auth: frontend completes phone verification, sends ID token here.
     * Backend verifies the token and issues a GullyGram JWT.
     */
    @Transactional
    public AuthResponse loginWithFirebaseToken(FirebaseTokenRequest request) {
        try {
            FirebaseToken decoded = FirebaseAuth.getInstance().verifyIdToken(request.getIdToken());
            String phone = (String) decoded.getClaims().get("phone_number");

            if (!StringUtils.hasText(phone)) {
                throw new BadRequestException("Firebase token does not contain a phone number");
            }

            User user = userRepository.findByPhone(phone)
                .orElseThrow(() -> new UnauthorizedException("No account linked to this phone number. Please sign up first."));

            assertLoginAllowed(user);

            UserProfile profile = userProfileRepository.findById(user.getId())
                .orElseThrow(() -> new BadRequestException("Profile not found"));

            String token = jwtUtil.generateToken(user.getId(), user.getRole());

            return AuthResponse.builder()
                .accessToken(token)
                .userId(user.getId())
                .role(user.getRole().name())
                .alias(profile.getAlias())
                .profileComplete(StringUtils.hasText(profile.getRealName()))
                .emailVerified(user.getEmailVerified() != null && user.getEmailVerified())
                .build();

        } catch (BadRequestException | UnauthorizedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Firebase token verification failed", e);
            throw new UnauthorizedException("Invalid Firebase token");
        }
    }

    /**
     * Firebase Phone Auth signup: frontend completes phone verification, sends the ID
     * token + chosen alias here. Creates a phone-only account (no email, no password).
     * Mirrors {@link #loginWithFirebaseToken} for the token-verify leg, but creates
     * instead of rejecting when the phone is new — this is what opens the WhatsApp
     * share-link funnel to recipients.
     */
    @Transactional
    public AuthResponse signupWithFirebaseToken(FirebasePhoneSignupRequest request) {
        String phone;
        try {
            FirebaseToken decoded = FirebaseAuth.getInstance().verifyIdToken(request.getIdToken());
            phone = (String) decoded.getClaims().get("phone_number");
        } catch (Exception e) {
            log.error("Firebase token verification failed during phone signup", e);
            throw new UnauthorizedException("Invalid Firebase token");
        }

        if (!StringUtils.hasText(phone)) {
            throw new BadRequestException("Firebase token does not contain a phone number");
        }

        if (userRepository.findByPhone(phone).isPresent()) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT,
                "An account already uses this phone — please log in.");
        }

        if (userProfileRepository.existsByAlias(request.getAlias())) {
            throw new BadRequestException("Alias already taken");
        }

        User user = User.builder()
            .phone(phone)
            .status(User.UserStatus.ACTIVE)
            .karmaScore(100)
            .accountType(User.AccountType.INDIVIDUAL)
            .role(resolveSignupRole(request.getRole(), null))
            .emailVerified(true)
            .build();

        user = userRepository.save(user);

        UserProfile profile = UserProfile.builder()
            .user(user)
            .alias(request.getAlias())
            .realName(request.getRealName())
            .defaultRadiusKm(10)
            .build();

        userProfileRepository.save(profile);

        String token = jwtUtil.generateToken(user.getId(), user.getRole());

        return AuthResponse.builder()
            .accessToken(token)
            .userId(user.getId())
            .role(user.getRole().name())
            .alias(profile.getAlias())
            .profileComplete(StringUtils.hasText(profile.getRealName()))
            .emailVerified(true)
            .build();
    }

    /**
     * Google Sign-In: the frontend completes Google auth via Firebase and sends the
     * resulting ID token here. One call does both — logs in if the Google email
     * already has an account, creates a password-less account if it's new.
     */
    @Transactional
    public AuthResponse loginOrSignupWithGoogle(FirebaseTokenRequest request) {
        String email;
        String name;
        try {
            FirebaseToken decoded = FirebaseAuth.getInstance().verifyIdToken(request.getIdToken());
            email = (String) decoded.getClaims().get("email");
            name = (String) decoded.getClaims().get("name");
        } catch (Exception e) {
            log.error("Firebase token verification failed during Google sign-in", e);
            throw new UnauthorizedException("Invalid Firebase token");
        }

        if (!StringUtils.hasText(email)) {
            throw new BadRequestException("Google account has no email");
        }
        email = email.trim().toLowerCase();

        var existing = userRepository.findByEmail(email);
        if (existing.isPresent()) {
            User user = existing.get();
            assertLoginAllowed(user);
            applyAdminEmailPromotion(user);
            UserProfile profile = userProfileRepository.findById(user.getId())
                .orElseThrow(() -> new BadRequestException("Profile not found"));
            return AuthResponse.builder()
                .accessToken(jwtUtil.generateToken(user.getId(), user.getRole()))
                .userId(user.getId())
                .role(user.getRole().name())
                .alias(profile.getAlias())
                .profileComplete(StringUtils.hasText(profile.getRealName()))
                .emailVerified(true)
                .newUser(false)
                .build();
        }

        // New account — Google has already verified the email, so no password and no
        // verification needed. Alias is auto-generated; the user can rename it later.
        User user = User.builder()
            .email(email)
            .status(User.UserStatus.ACTIVE)
            .karmaScore(100)
            .accountType(User.AccountType.INDIVIDUAL)
            .role(resolveSignupRole(request.getRole(), email))
            .emailVerified(true)
            .build();
        user = userRepository.save(user);

        String aliasSeed = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
        UserProfile profile = UserProfile.builder()
            .user(user)
            .alias(generateUniqueAlias(aliasSeed))
            .realName(StringUtils.hasText(name) ? name : null)
            .defaultRadiusKm(10)
            .build();
        userProfileRepository.save(profile);

        return AuthResponse.builder()
            .accessToken(jwtUtil.generateToken(user.getId(), user.getRole()))
            .userId(user.getId())
            .role(user.getRole().name())
            .alias(profile.getAlias())
            .profileComplete(StringUtils.hasText(profile.getRealName()))
            .emailVerified(true)
            .newUser(true)
            .build();
    }

    /** Build an alias matching {@code ^[a-zA-Z0-9_]+$} (3-50 chars), unique vs existing profiles. */
    /** Package-private: also used by CoachAdminService when provisioning coach accounts. */
    String generateUniqueAlias(String seed) {
        String base = (seed == null ? "" : seed.toLowerCase().replaceAll("[^a-z0-9_]", ""));
        if (base.length() < 3) base = base + "user";
        if (base.length() > 40) base = base.substring(0, 40);
        String candidate = base;
        Random random = new Random();
        int attempts = 0;
        while (userProfileRepository.existsByAlias(candidate) && attempts < 25) {
            candidate = base + (random.nextInt(9000) + 1000);
            attempts++;
        }
        return candidate;
    }

    /**
     * Existing phone-OTP sign-in flow (unchanged).
     */
    @Transactional
    public void requestOtp(OtpRequest request) {
        LocalDateTime fiveMinutesAgo = LocalDateTime.now().minusMinutes(5);
        var recentOtps = otpVerificationRepository.findByPhoneAndCreatedAtAfter(
            request.getPhone(), fiveMinutesAgo
        );

        if (recentOtps.size() >= 3) {
            throw new BadRequestException("Too many OTP requests. Please try again later.");
        }

        String otpCode = generateOtp();
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(otpExpirationMinutes);

        OtpVerification otp = OtpVerification.builder()
            .phone(request.getPhone())
            .otpCode(otpCode)
            .verified(false)
            .expiresAt(expiresAt)
            .build();

        otpVerificationRepository.save(otp);

        log.info("OTP for {}: {}", request.getPhone(), otpCode);
    }

    @Transactional
    public AuthResponse verifyOtp(OtpVerifyRequest request) {
        OtpVerification otp = otpVerificationRepository
            .findTopByPhoneAndVerifiedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
                request.getPhone(), LocalDateTime.now()
            )
            .orElseThrow(() -> new BadRequestException("Invalid or expired OTP"));

        if (!otp.getOtpCode().equals(request.getOtpCode())) {
            throw new BadRequestException("Invalid OTP code");
        }

        otp.setVerified(true);
        otp.setVerifiedAt(LocalDateTime.now());
        otpVerificationRepository.save(otp);

        User user = userRepository.findByPhone(request.getPhone()).orElse(null);

        if (user != null) {
            assertLoginAllowed(user);
        }

        if (user == null) {
            if (userProfileRepository.existsByAlias(request.getAlias())) {
                throw new BadRequestException("Alias already taken");
            }

            user = User.builder()
                .phone(request.getPhone())
                .status(User.UserStatus.ACTIVE)
                .karmaScore(100)
                .build();

            user = userRepository.save(user);

            UserProfile profile = UserProfile.builder()
                .user(user)
                .alias(request.getAlias())
                .realName(request.getRealName())
                .defaultRadiusKm(10)
                .build();

            userProfileRepository.save(profile);
        }

        UserProfile profile = userProfileRepository.findById(user.getId())
            .orElseThrow(() -> new BadRequestException("Profile not found"));

        String token = jwtUtil.generateToken(user.getId(), user.getRole());

        return AuthResponse.builder()
            .accessToken(token)
            .userId(user.getId())
            .role(user.getRole().name())
            .alias(profile.getAlias())
            .profileComplete(StringUtils.hasText(profile.getRealName()))
            .emailVerified(user.getEmailVerified() != null && user.getEmailVerified())
            .build();
    }

    /**
     * Forgot password: generates a reset token and emails it.
     * Always succeeds even if the email is not registered (anti-enumeration).
     */
    @Transactional
    public void requestPasswordReset(ForgotPasswordRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        userRepository.findByEmail(email).ifPresent(user -> {
            String token = UUID.randomUUID().toString();
            user.setPasswordResetToken(token);
            user.setPasswordResetExpiresAt(LocalDateTime.now().plusMinutes(resetExpiryMinutes));
            userRepository.save(user);

            try {
                emailService.sendPasswordResetEmail(email, token);
            } catch (Exception e) {
                log.error("Failed to send password reset email to {}", email, e);
            }
        });
    }

    /**
     * Reset password: validates the token and sets the new password.
     */
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        User user = userRepository.findByPasswordResetToken(request.getToken())
            .orElseThrow(() -> new BadRequestException("Invalid or expired reset link"));

        if (user.getPasswordResetExpiresAt() == null
                || user.getPasswordResetExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("This reset link has expired. Please request a new one.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setPasswordResetToken(null);
        user.setPasswordResetExpiresAt(null);
        userRepository.save(user);

        log.info("Password reset for user {}", user.getId());
    }

    private String generateOtp() {
        Random random = new Random();
        int otp = random.nextInt((int) Math.pow(10, otpLength));
        return String.format("%0" + otpLength + "d", otp);
    }
}
