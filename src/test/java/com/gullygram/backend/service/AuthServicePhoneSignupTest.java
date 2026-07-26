package com.gullygram.backend.service;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import com.gullygram.backend.dto.request.FirebasePhoneSignupRequest;
import com.gullygram.backend.dto.response.AuthResponse;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.exception.UnauthorizedException;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.security.JwtUtil;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link AuthService#signupWithFirebaseToken} — the Firebase
 * create-if-new phone signup that opens the WhatsApp share funnel to recipients.
 *
 * <p>The Firebase {@code verifyIdToken} call is a static, so we mock
 * {@link FirebaseAuth} statically to drive the token-verify leg deterministically.
 */
@ExtendWith(MockitoExtension.class)
class AuthServicePhoneSignupTest {

    @Mock private UserRepository userRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private JwtUtil jwtUtil;

    @InjectMocks private AuthService authService;

    private FirebasePhoneSignupRequest request;

    @BeforeEach
    void setUp() {
        request = new FirebasePhoneSignupRequest();
        request.setIdToken("fake-token");
        request.setAlias("cricketfan");
        request.setRealName("Ravi Kumar");
    }

    private MockedStatic<FirebaseAuth> stubFirebasePhone(String phone) {
        FirebaseAuth firebaseAuth = mock(FirebaseAuth.class);
        FirebaseToken token = mock(FirebaseToken.class);
        when(token.getClaims()).thenReturn(Map.of("phone_number", phone));
        try {
            when(firebaseAuth.verifyIdToken("fake-token")).thenReturn(token);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        MockedStatic<FirebaseAuth> mocked = mockStatic(FirebaseAuth.class);
        mocked.when(FirebaseAuth::getInstance).thenReturn(firebaseAuth);
        return mocked;
    }

    @Test
    @DisplayName("Creates a phone-only user (email null, passwordHash null, emailVerified true) when phone is new")
    void signupWithFirebaseToken_createsPhoneOnlyUser_whenPhoneNew() {
        try (MockedStatic<FirebaseAuth> ignored = stubFirebasePhone("+919431909029")) {
            when(userRepository.findByPhone("+919431909029")).thenReturn(Optional.empty());
            when(userProfileRepository.existsByAlias("cricketfan")).thenReturn(false);
            when(userRepository.save(any(User.class))).thenAnswer(inv -> {
                User u = inv.getArgument(0);
                if (u.getId() == null) u.setId(UUID.randomUUID());
                return u;
            });
            when(jwtUtil.generateToken(any(), any())).thenReturn("jwt-token");

            AuthResponse response = authService.signupWithFirebaseToken(request);

            ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
            verify(userRepository).save(userCaptor.capture());
            User saved = userCaptor.getValue();
            assertNull(saved.getEmail(), "phone-only signup must have null email");
            assertNull(saved.getPasswordHash(), "phone-only signup must have null passwordHash");
            assertEquals("+919431909029", saved.getPhone());
            assertTrue(Boolean.TRUE.equals(saved.getEmailVerified()),
                    "phone users have no email so emailVerified must be true");

            ArgumentCaptor<UserProfile> profileCaptor = ArgumentCaptor.forClass(UserProfile.class);
            verify(userProfileRepository).save(profileCaptor.capture());
            assertEquals("cricketfan", profileCaptor.getValue().getAlias());

            assertEquals("jwt-token", response.getAccessToken());
            assertTrue(response.isEmailVerified());
        }
    }

    @Test
    @DisplayName("Throws 409 CONFLICT when the phone already has an account")
    void signupWithFirebaseToken_throws409_whenPhoneAlreadyExists() {
        try (MockedStatic<FirebaseAuth> ignored = stubFirebasePhone("+919431909029")) {
            when(userRepository.findByPhone("+919431909029"))
                    .thenReturn(Optional.of(User.builder().id(UUID.randomUUID()).build()));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> authService.signupWithFirebaseToken(request));

            assertEquals(org.springframework.http.HttpStatus.CONFLICT, ex.getStatusCode());
            verify(userRepository, never()).save(any());
        }
    }

    @Test
    @DisplayName("Throws UnauthorizedException when the Firebase token is invalid")
    void signupWithFirebaseToken_throwsOnInvalidToken() {
        // No FirebaseApp initialized in the test JVM → getInstance() throws → caught as unauthorized.
        assertThrows(UnauthorizedException.class,
                () -> authService.signupWithFirebaseToken(request));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("DTO validation rejects a blank alias")
    void firebasePhoneSignupRequest_rejectsBlankAlias() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            FirebasePhoneSignupRequest bad = new FirebasePhoneSignupRequest();
            bad.setIdToken("fake-token");
            bad.setAlias("");

            Set<ConstraintViolation<FirebasePhoneSignupRequest>> violations = validator.validate(bad);

            assertFalse(violations.isEmpty(), "blank alias must fail bean validation");
            assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("alias")));
        }
    }
}
