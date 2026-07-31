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

    /** Real name, so login-less children aren't anonymous rows in the list. */
    private String realName;

    /** True for a credential-less child profile — no email, phone or password. */
    private boolean managedAccount;

    /** Guardian's name when one is linked; null means nobody is watching yet. */
    private String guardianName;

    public static AdminUserResponse from(User user, String alias) {
        return from(user, alias, null, null);
    }

    public static AdminUserResponse from(User user, String alias, String realName, String guardianName) {
        return AdminUserResponse.builder()
            .userId(user.getId())
            .email(user.getEmail())
            .phone(user.getPhone())
            .alias(alias)
            .role(user.getRole().name())
            .status(user.getStatus().name())
            .createdAt(user.getCreatedAt())
            .realName(realName)
            .managedAccount(user.isManagedKid())
            .guardianName(guardianName)
            .build();
    }
}
