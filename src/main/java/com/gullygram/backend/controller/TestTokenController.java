package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/test-token")
@RequiredArgsConstructor
public class TestTokenController {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    @Value("${app.jwt.secret:gullygram-super-secret-key-change-in-production-minimum-256-bits}")
    private String jwtSecret;

    @PostMapping("/{userId}")
    public ResponseEntity<ApiResponse<Map<String, String>>> generateTestToken(
            @PathVariable UUID userId,
            @RequestParam(defaultValue = "USER") String role) {

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("User not found"));

        User.Role userRole = User.Role.valueOf(role.toUpperCase());
        String token = jwtUtil.generateToken(userId, userRole);

        return ResponseEntity.ok(ApiResponse.success(
            "Test token generated",
            Map.of("token", token, "userId", userId.toString(), "role", role)
        ));
    }
}
