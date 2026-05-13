package com.gullygram.backend.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class CircleResponse {
    private UUID id;
    private String name;
    private String description;
    @JsonProperty("isPublic")
    private boolean isPublic;
    private String bannerUrl;
    private BigDecimal pricePerMonth;
    private UUID createdBy;
    private Double lat;
    private Double lon;
    private String geohash;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Enriched fields
    @Builder.Default
    private int memberCount = 0;
    private Boolean isMember;    // null = not checked, true/false = known
    private String userRole;     // OWNER, ADMIN, MEMBER or null
    private String lastBroadcastContent;
    private LocalDateTime lastBroadcastAt;

    /** Only populated after the user has RSVP'd to their first huddle in this circle. */
    private String communityInviteUrl;
}
