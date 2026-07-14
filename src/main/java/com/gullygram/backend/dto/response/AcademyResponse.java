package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AcademyResponse {
    private UUID id;
    private String name;
    private String description;
    private String category;
    private String bannerUrl;
    private Double lat;
    private Double lon;
    private UUID ownerId;
    private String defaultWhatsappNumber;
    private boolean hasBankAccount;

    /** UPI ID parents pay directly — used to render a QR on the batch roster. */
    private String upiId;

    /** The caller's role on this academy: OWNER / MANAGER / COACH, or null. */
    private String myRole;

    private LocalDateTime createdAt;
}
