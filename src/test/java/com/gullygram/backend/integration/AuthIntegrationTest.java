package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.LoginRequest;
import com.gullygram.backend.dto.request.SignupRequest;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for AuthController: signup, login, validation, JWT.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class AuthIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PostRepository postRepository;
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

    // ========== SIGNUP TESTS ==========

    @Test
    public void testSignup_Success() throws Exception {
        SignupRequest req = validSignup("signup1");

        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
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

        // First signup
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        // Duplicate signup with same email
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testSignup_ShortPassword_ShouldFail() throws Exception {
        SignupRequest req = validSignup("short");
        req.setPassword("12345"); // Less than 6 chars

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
    public void testSignup_InvalidAliasChars_ShouldFail() throws Exception {
        SignupRequest req = validSignup("badalias");
        req.setAlias("user@name!"); // Special chars not allowed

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

    // ========== LOGIN TESTS ==========

    @Test
    public void testLogin_Success() throws Exception {
        // First create a user
        SignupRequest signupReq = validSignup("login");
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(signupReq)))
                .andExpect(status().isCreated());

        // Login
        LoginRequest loginReq = new LoginRequest();
        loginReq.setEmail("user_login@test.com");
        loginReq.setPassword("Password123");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.accessToken").exists())
                .andExpect(jsonPath("$.data.userId").exists());
    }

    @Test
    public void testLogin_WrongPassword_ShouldFail() throws Exception {
        SignupRequest signupReq = validSignup("wrongpw");
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(signupReq)))
                .andExpect(status().isCreated());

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

    // ========== JWT TOKEN TESTS ==========

    @Test
    public void testProtectedEndpoint_WithValidToken() throws Exception {
        // Signup to get a token
        SignupRequest req = validSignup("tokentest");
        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        String token = objectMapper.readTree(responseBody).path("data").path("accessToken").asText();

        // Access protected endpoint with valid token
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
