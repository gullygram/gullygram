package com.gullygram.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutoEnrollmentPreferenceDto {
    private UUID userId;
    private Boolean autoEnrollEnabled;
    private Boolean showUnenrolledClasses;
}
