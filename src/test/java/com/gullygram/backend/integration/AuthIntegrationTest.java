package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.LoginRequest;
import com.gullygram.backend.dto.request.SignupRequest;
import com.gullygram.backend.entity.LoginOtp;
import com.gullygram.backend.repository.LoginOtpRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.repository.PostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for AuthController: signup, login 2FA, OTP verify,
 * forgot/reset password, JWT auth, and Firebase phone stub.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class AuthIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private LoginOtpRepository loginOtpRepository;
    @Autowired private ObjectMapper objectMapper;

    @BeforeEach
    public void setup() {
        postRepository.deleteAll();
        userRepository.deleteAll();
    }

    private SignupRequest validSignup(String suffix) {
        SignupRequest req = new SignupRequest();
        req.setEmail("user_" + suffix + "@test.com");
        req.setPassword("Password123");
        req.setAlias("TestUser_" + suffix);
        req.setRealName("Test User " + suffix);
        return req;
    }

    private String signup(String suffix) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validSignup(suffix))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    // ========== SIGNUP TESTS ==========

    @Test
    public void testSignup_Success() throws Exception {
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validSignup("signup1"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.accessToken").exists())
                .andExpect(jsonPath("$.data.userId").exists())
                .andExpect(jsonPath("$.data.tokenType", is("Bearer")));

        assertEquals(1, userRepository.count());
    }

    @Test
    public void testSignup_DuplicateEmail_ShouldFail() throws Exception {
        SignupRequest req = validSignup("dup");
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testSignup_ShortPassword_ShouldFail() throws Exception {
        SignupRequest req = validSignup("short");
        req.setPassword("12345");
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testSignup_EmptyAlias_ShouldFail() throws Exception {
        SignupRequest req = validSignup("noalias");
        req.setAlias("");
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testSignup_InvalidEmail_ShouldFail() throws Exception {
        SignupRequest req = validSignup("bademail");
        req.setEmail("not-an-email");
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    // ========== LOGIN 2FA TESTS ==========

    @Test
    public void testLogin_CorrectPassword_ReturnsAccessTokenDirectly() throws Exception {
        // Login is now single-step: a correct password issues a JWT immediately,
        // no email-OTP second factor (the OTP step was removed for UX).
        signup("login2fa");

        LoginRequest loginReq = new LoginRequest();
        loginReq.setEmail("user_login2fa@test.com");
        loginReq.setPassword("Password123");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.accessToken").exists())
                .andExpect(jsonPath("$.data.userId").exists())
                .andExpect(jsonPath("$.data.otpRequired", is(false)));
    }

    @Test
    public void testLogin_WrongPassword_ShouldFail() throws Exception {
        signup("wrongpw");

        LoginRequest loginReq = new LoginRequest();
        loginReq.setEmail("user_wrongpw@test.com");
        loginReq.setPassword("WrongPassword");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testLogin_NonExistentUser_ShouldFail() throws Exception {
        LoginRequest loginReq = new LoginRequest();
        loginReq.setEmail("nobody@test.com");
        loginReq.setPassword("Password123");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().is4xxClientError());
    }

    // ========== OTP VERIFY TESTS ==========

    @Test
    public void testLogin_SingleStep_NoOtpRecordCreated() throws Exception {
        // After removing the email-OTP step, login() must NOT create a LoginOtp
        // row — it just validates the password and issues a JWT.
        signup("otpflow");

        LoginRequest loginReq = new LoginRequest();
        loginReq.setEmail("user_otpflow@test.com");
        loginReq.setPassword("Password123");

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").exists())
                .andReturn();

        String userId = objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("userId").asText();

        UUID userUuid = UUID.fromString(userId);
        List<LoginOtp> otps = loginOtpRepository.findAll().stream()
                .filter(o -> o.getUserId().equals(userUuid))
                .toList();
        assertTrue(otps.isEmpty(), "Single-step login must not generate a LoginOtp row");
    }

    @Test
    public void testLoginOtpVerify_WrongCode_ShouldFail() throws Exception {
        signup("wrongotp");

        LoginRequest loginReq = new LoginRequest();
        loginReq.setEmail("user_wrongotp@test.com");
        loginReq.setPassword("Password123");

        MvcResult step1 = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();

        String userId = objectMapper.readTree(step1.getResponse().getContentAsString())
                .path("data").path("userId").asText();

        mockMvc.perform(post("/api/auth/login/verify-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "userId", userId,
                        "otpCode", "000000"
                ))))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testLoginOtpVerify_InvalidUserId_ShouldFail() throws Exception {
        mockMvc.perform(post("/api/auth/login/verify-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "userId", UUID.randomUUID().toString(),
                        "otpCode", "123456"
                ))))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testLoginOtpVerify_MissingFields_ShouldFail() throws Exception {
        mockMvc.perform(post("/api/auth/login/verify-otp")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ========== FORGOT PASSWORD TESTS ==========

    @Test
    public void testForgotPassword_ExistingEmail_ReturnsSuccess() throws Exception {
        signup("forgotpw");

        // Always returns success — even for existing emails (anti-enumeration)
        mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "user_forgotpw@test.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        // Verify token was saved in DB
        var user = userRepository.findByEmail("user_forgotpw@test.com").orElseThrow();
        assertNotNull(user.getPasswordResetToken(), "Reset token should be saved");
        assertNotNull(user.getPasswordResetExpiresAt(), "Reset expiry should be set");
    }

    @Test
    public void testForgotPassword_NonExistentEmail_StillReturnsSuccess() throws Exception {
        // Anti-enumeration: always 200 even if email not registered
        mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "ghost@test.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));
    }

    @Test
    public void testForgotPassword_InvalidEmail_ShouldFail() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "not-an-email"))))
                .andExpect(status().isBadRequest());
    }

    // ========== RESET PASSWORD TESTS ==========

    @Test
    public void testResetPassword_FullFlow_Success() throws Exception {
        signup("resetpw");

        // Request reset
        mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "user_resetpw@test.com"))))
                .andExpect(status().isOk());

        // Grab token from DB
        var user = userRepository.findByEmail("user_resetpw@test.com").orElseThrow();
        String resetToken = user.getPasswordResetToken();
        assertNotNull(resetToken);

        // Reset password
        mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "token", resetToken,
                        "newPassword", "NewPassword456"
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        // Verify token is cleared
        var updatedUser = userRepository.findByEmail("user_resetpw@test.com").orElseThrow();
        assertNull(updatedUser.getPasswordResetToken(), "Reset token should be cleared after use");

        // Verify can login with new password (single-step → returns accessToken directly)
        LoginRequest loginReq = new LoginRequest();
        loginReq.setEmail("user_resetpw@test.com");
        loginReq.setPassword("NewPassword456");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").exists());

        // Verify old password no longer works
        loginReq.setPassword("Password123");
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testResetPassword_InvalidToken_ShouldFail() throws Exception {
        mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "token", "invalid-token-xyz",
                        "newPassword", "NewPassword456"
                ))))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testResetPassword_ShortPassword_ShouldFail() throws Exception {
        mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "token", "some-token",
                        "newPassword", "123"
                ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testResetPassword_ReusedToken_ShouldFail() throws Exception {
        signup("reusedtoken");

        mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "user_reusedtoken@test.com"))))
                .andExpect(status().isOk());

        var user = userRepository.findByEmail("user_reusedtoken@test.com").orElseThrow();
        String resetToken = user.getPasswordResetToken();

        // First use — succeeds
        mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "token", resetToken,
                        "newPassword", "NewPassword456"
                ))))
                .andExpect(status().isOk());

        // Second use — token cleared, should fail
        mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "token", resetToken,
                        "newPassword", "AnotherPassword789"
                ))))
                .andExpect(status().is4xxClientError());
    }

    // ========== FIREBASE PHONE ENDPOINT STUB TEST ==========

    @Test
    public void testFirebasePhone_MissingToken_ShouldFail() throws Exception {
        mockMvc.perform(post("/api/auth/firebase/phone")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("idToken", ""))))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void testFirebasePhone_InvalidToken_ShouldFail() throws Exception {
        // Real Firebase token verification will reject this dummy token
        mockMvc.perform(post("/api/auth/firebase/phone")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("idToken", "invalid.firebase.token"))))
                .andExpect(status().is4xxClientError());
    }

    // ========== JWT TOKEN TESTS ==========

    @Test
    public void testProtectedEndpoint_WithValidToken() throws Exception {
        String token = signup("tokentest");

        mockMvc.perform(get("/api/notifications/unread-count")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    public void testProtectedEndpoint_WithoutToken_ShouldFail() throws Exception {
        mockMvc.perform(get("/api/notifications/unread-count"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testProtectedEndpoint_WithInvalidToken_ShouldFail() throws Exception {
        mockMvc.perform(get("/api/notifications/unread-count")
                .header("Authorization", "Bearer invalid.token.here"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testPublicEndpoint_NoAuth() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk());
    }
}
