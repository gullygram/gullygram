package com.gullygram.backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.FcmTokenRequest;
import com.gullygram.backend.entity.FcmToken;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.FcmTokenRepository;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FcmController.class)
@ActiveProfiles("test")
public class FcmControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private FcmTokenRepository fcmTokenRepository;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private com.gullygram.backend.security.JwtUtil jwtUtil;

    @Autowired
    private ObjectMapper objectMapper;

    private UUID userId;
    private User user;
    private FcmTokenRequest request;

    @BeforeEach
    public void setup() {
        userId = UUID.randomUUID();
        user = User.builder().id(userId).email("test@test.com").build();
        request = new FcmTokenRequest();
        request.setToken("test-fcm-token");
        request.setDeviceType("android");
    }

    @Test
    public void testRegisterToken_NewToken() throws Exception {
        String validUuid = UUID.randomUUID().toString();
        
        when(userRepository.findById(any(UUID.class))).thenReturn(Optional.of(user));
        when(fcmTokenRepository.findByToken(request.getToken())).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/notifications/fcm/token")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(validUuid))
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(fcmTokenRepository, times(1)).save(any(FcmToken.class));
    }

    @Test
    @WithMockUser
    public void testUnregisterToken() throws Exception {
        mockMvc.perform(delete("/api/notifications/fcm/token")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(fcmTokenRepository, times(1)).deleteByToken(request.getToken());
    }
}
