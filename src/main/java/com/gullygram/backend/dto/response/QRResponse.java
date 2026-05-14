package com.gullygram.backend.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class QRResponse {
    private String token;

    // Serialized as UTC ISO-8601 with Z suffix so frontend Date parsing is timezone-safe
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
    private LocalDateTime expiresAt;

    private int checkedInCount;
    private int totalParticipants;
}
