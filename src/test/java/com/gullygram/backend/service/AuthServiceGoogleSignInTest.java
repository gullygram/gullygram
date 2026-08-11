package com.gullygram.backend.service;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import com.gullygram.backend.dto.request.FirebaseTokenRequest;
import com.gullygram.backend.dto.response.AuthResponse;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link AuthService#loginOrSignupWithGoogle} — the one-call
 * Google sign-in path that creates the account if the email is new or logs in
 * if it exists. Mocks {@link FirebaseAuth} statically.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceGoogleSignInTest {

    @Mock private UserRepository userRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private JwtUtil jwtUtil;

    @InjectMocks private AuthService authService;

    private FirebaseTokenRequest request;

    @BeforeEach
    void setUp() {
        request = new FirebaseTokenRequest();
        request.setIdToken("google-token");
    }

    private MockedStatic<FirebaseAuth> stubGoogleClaims(String email, String name) {
        FirebaseAuth firebaseAuth = mock(FirebaseAuth.class);
        FirebaseToken token = mock(FirebaseToken.class);
        when(token.getClaims()).thenReturn(Map.of("email", email, "name", name));
        try {
            when(firebaseAuth.verifyIdToken("google-token")).thenReturn(token);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        MockedStatic<FirebaseAuth> mocked = mockStatic(FirebaseAuth.class);
        mocked.when(FirebaseAuth::getInstance).thenReturn(firebaseAuth);
        return mocked;
    }

    @Test
    @DisplayName("Creates a password-less, email-verified user when the Google email is new")
    void loginOrSignupWithGoogle_createsUser_whenEmailNew() {
        try (MockedStatic<FirebaseAuth> ignored = stubGoogleClaims("ravi.kumar@gmail.com", "Ravi Kumar")) {
            when(userRepository.findByEmail("ravi.kumar@gmail.com")).thenReturn(Optional.empty());
            when(userProfileRepository.existsByAlias(any())).thenReturn(false);
            when(userRepository.save(any(User.class))).thenAnswer(inv -> {
                User u = inv.getArgument(0);
                if (u.getId() == null) u.setId(UUID.randomUUID());
                return u;
            });
            when(jwtUtil.generateToken(any(), any())).thenReturn("jwt");

            AuthResponse response = authService.loginOrSignupWithGoogle(request);

            ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
            verify(userRepository).save(userCaptor.capture());
            User saved = userCaptor.getValue();
            assertEquals("ravi.kumar@gmail.com", saved.getEmail());
            assertNull(saved.getPasswordHash(), "Google users have no password");
            assertTrue(Boolean.TRUE.equals(saved.getEmailVerified()),
                    "Google emails are pre-verified");

            ArgumentCaptor<UserProfile> profileCaptor = ArgumentCaptor.forClass(UserProfile.class);
            verify(userProfileRepository).save(profileCaptor.capture());
            assertEquals("Ravi Kumar", profileCaptor.getValue().getRealName());
            assertTrue(profileCaptor.getValue().getAlias().startsWith("ravikumar"),
                    "Alias seed should derive from the email local-part");

            assertTrue(response.isNewUser(), "newUser must be true for a fresh signup");
            assertEquals("jwt", response.getAccessToken());
        }
    }

    @Test
    @DisplayName("Logs in an existing user (no new row) when the Google email already exists")
    void loginOrSignupWithGoogle_logsIn_whenEmailExists() {
        try (MockedStatic<FirebaseAuth> ignored = stubGoogleClaims("existing@gmail.com", "Existing User")) {
            UUID existingId = UUID.randomUUID();
            User existing = User.builder().id(existingId).email("existing@gmail.com").build();
            when(userRepository.findByEmail("existing@gmail.com")).thenReturn(Optional.of(existing));
            UserProfile profile = UserProfile.builder().alias("existing").realName("Existing User").build();
            when(userProfileRepository.findById(existingId)).thenReturn(Optional.of(profile));
            when(jwtUtil.generateToken(eq(existingId), any())).thenReturn("existing-jwt");

            AuthResponse response = authService.loginOrSignupWithGoogle(request);

            assertFalse(response.isNewUser(), "newUser must be false for a returning user");
            assertEquals("existing-jwt", response.getAccessToken());
            assertEquals("existing", response.getAlias());
            verify(userRepository, never()).save(any());
        }
    }

    @Test
    @DisplayName("generateUniqueAlias appends a numeric suffix on collision")
    void generateUniqueAlias_resolvesCollision() {
        try (MockedStatic<FirebaseAuth> ignored = stubGoogleClaims("ravi.kumar@gmail.com", "Ravi Kumar")) {
            when(userRepository.findByEmail(any())).thenReturn(Optional.empty());
            // First candidate ("ravikumar") collides; second attempt is free.
            when(userProfileRepository.existsByAlias("ravikumar")).thenReturn(true);
            when(userProfileRepository.existsByAlias(org.mockito.ArgumentMatchers.argThat(
                    s -> s != null && s.startsWith("ravikumar") && !s.equals("ravikumar"))))
                    .thenReturn(false);
            when(userRepository.save(any(User.class))).thenAnswer(inv -> {
                User u = inv.getArgument(0);
                if (u.getId() == null) u.setId(UUID.randomUUID());
                return u;
            });
            when(jwtUtil.generateToken(any(), any())).thenReturn("jwt");

            authService.loginOrSignupWithGoogle(request);

            ArgumentCaptor<UserProfile> profileCaptor = ArgumentCaptor.forClass(UserProfile.class);
            verify(userProfileRepository).save(profileCaptor.capture());
            String alias = profileCaptor.getValue().getAlias();
            assertTrue(alias.startsWith("ravikumar") && !alias.equals("ravikumar"),
                    "Collision should have produced a suffixed alias, got: " + alias);
        }
    }
}
