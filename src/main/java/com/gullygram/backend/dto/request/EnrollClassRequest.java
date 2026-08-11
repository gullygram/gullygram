package com.gullygram.backend.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnrollClassRequest {
    private UUID classId;
    private UUID userId; // Optional, defaults to authenticated user
}
