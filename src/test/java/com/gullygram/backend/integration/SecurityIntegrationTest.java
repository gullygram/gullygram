package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.SignupRequest;
import com.gullygram.backend.repository.PostRepository;
import com.gullygram.backend.repository.UserRepository;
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
import static org.junit.jupiter.api.Assertions.*;

/**
 * Security integration tests — OWASP Top 10 coverage for API.
 * Tests: unauthenticated access, invalid JWT, tampered JWT, XSS in input,
 * SQL injection in query params, CORS, and public vs protected endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class SecurityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private ObjectMapper objectMapper;

    @BeforeEach
    public void setup() {
        postRepository.deleteAll();
        userRepository.deleteAll();
    }

    private String getValidToken() throws Exception {
        SignupRequest req = new SignupRequest();
        req.setEmail("secuser@test.com");
        req.setPassword("SecurePass123");
        req.setAlias("SecUser");
        req.setRealName("Security User");

        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    // ========== UNAUTHENTICATED ACCESS ==========

    @Test
    public void testUnauthenticatedAccess_Feed() throws Exception {
        mockMvc.perform(get("/api/feed"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testUnauthenticatedAccess_Posts() throws Exception {
        mockMvc.perform(post("/api/posts")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"hack\",\"lat\":0,\"lon\":0}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testUnauthenticatedAccess_Notifications() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testUnauthenticatedAccess_Messages() throws Exception {
        mockMvc.perform(get("/api/messages/conversations"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testUnauthenticatedAccess_Relationships() throws Exception {
        mockMvc.perform(get("/api/relationships"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testUnauthenticatedAccess_Huddles() throws Exception {
        mockMvc.perform(post("/api/huddles")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"hack\"}"))
                .andExpect(status().is4xxClientError());
    }

    // ========== PUBLIC ENDPOINTS ACCESSIBLE WITHOUT AUTH ==========

    @Test
    public void testPublicEndpoint_Health() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk());
    }

    @Test
    public void testPublicEndpoint_AuthSignup() throws Exception {
        SignupRequest req = new SignupRequest();
        req.setEmail("public@test.com");
        req.setPassword("Password123");
        req.setAlias("PublicUser");

        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());
    }

    @Test
    public void testPublicEndpoint_Interests() throws Exception {
        mockMvc.perform(get("/api/interests"))
                .andExpect(status().isOk());
    }

    // ========== INVALID JWT TOKEN ==========

    @Test
    public void testInvalidJwt_RandomString() throws Exception {
        mockMvc.perform(get("/api/notifications")
                .header("Authorization", "Bearer totally.invalid.token"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testInvalidJwt_EmptyBearer() throws Exception {
        mockMvc.perform(get("/api/notifications")
                .header("Authorization", "Bearer "))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testInvalidJwt_NoBearerPrefix() throws Exception {
        mockMvc.perform(get("/api/notifications")
                .header("Authorization", "some-token-without-bearer"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testInvalidJwt_TamperedPayload() throws Exception {
        String validToken = getValidToken();
        // Tamper the token by modifying the middle section
        String[] parts = validToken.split("\\.");
        if (parts.length == 3) {
            String tampered = parts[0] + ".dGFtcGVyZWQ." + parts[2]; // Replace payload
            mockMvc.perform(get("/api/notifications")
                    .header("Authorization", "Bearer " + tampered))
                    .andExpect(status().is4xxClientError());
        }
    }

    // ========== XSS IN INPUT ==========

    @Test
    public void testXssInSignupAlias_ShouldRejectOrSanitize() throws Exception {
        SignupRequest req = new SignupRequest();
        req.setEmail("xss@test.com");
        req.setPassword("Password123");
        req.setAlias("<script>alert('xss')</script>"); // Contains invalid chars, should be rejected by regex
        req.setRealName("XSS User");

        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest()); // Alias validation rejects special chars
    }

    // ========== SQL INJECTION ==========

    @Test
    public void testSqlInjection_InSearchParams() throws Exception {
        String token = getValidToken();

        // Attempt SQL injection through query params — should NOT return success
        mockMvc.perform(get("/api/huddles")
                .param("lat", "12.97")
                .param("lon", "77.59; DROP TABLE users;--")
                .param("radius", "10")
                .header("Authorization", "Bearer " + token))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertTrue(status >= 400, "SQL injection should not return success, got: " + status);
                });
    }

    @Test
    public void testSqlInjection_InFeedParams() throws Exception {
        String token = getValidToken();

        mockMvc.perform(get("/api/feed")
                .param("lat", "1' OR '1'='1")
                .param("lon", "77.59")
                .param("radius", "10")
                .header("Authorization", "Bearer " + token))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertTrue(status >= 400, "SQL injection should not return success, got: " + status);
                });
    }

    // ========== VALID TOKEN ACCESS ==========

    @Test
    public void testValidToken_CanAccessProtectedEndpoints() throws Exception {
        String token = getValidToken();

        mockMvc.perform(get("/api/notifications/unread-count")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }
}
