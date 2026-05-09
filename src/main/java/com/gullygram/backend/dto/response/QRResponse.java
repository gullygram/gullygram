package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class QRResponse {
    private String token;
    private LocalDateTime expiresAt;
    private int checkedInCount;
    private int totalParticipants;
}
