package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CircleBroadcastRequest {
    @NotBlank(message = "Broadcast content cannot be empty")
    @Size(max = 2000, message = "Broadcast message cannot exceed 2000 characters")
    private String content;
}
