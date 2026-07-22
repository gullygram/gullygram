package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserResponse {

    private UUID userId;
    private String email;
    private String phone;
    private String alias;
    private String role;
    private String status;
    private LocalDateTime createdAt;

    public static AdminUserResponse from(User user, String alias) {
        return AdminUserResponse.builder()
            .userId(user.getId())
            .email(user.getEmail())
            .phone(user.getPhone())
            .alias(alias)
            .role(user.getRole().name())
            .status(user.getStatus().name())
            .createdAt(user.getCreatedAt())
            .build();
    }
}
