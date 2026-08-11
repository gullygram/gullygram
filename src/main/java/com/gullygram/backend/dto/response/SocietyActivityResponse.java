package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.SocietyActivity;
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
public class SocietyActivityResponse {

    private UUID id;
    private String message;
    private LocalDateTime createdAt;

    public static SocietyActivityResponse from(SocietyActivity a) {
        return SocietyActivityResponse.builder()
            .id(a.getId())
            .message(a.getMessage())
            .createdAt(a.getCreatedAt())
            .build();
    }
}
