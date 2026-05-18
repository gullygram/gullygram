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

    /** Only populated once the requesting member is entitled to see it (FREE/ACTIVE/EXPIRED). */
    private String communityInviteUrl;

    // ── Paid-circle fields ──
    /** True when pricePerMonth > 0. */
    private boolean paid;
    /** Coach WhatsApp DM number — surfaced to trial+ members. */
    private String coachWhatsappNumber;
    private Integer trialSessionsAllowed;

    /** The requesting user's subscription status: FREE/TRIAL/TRIAL_EXPIRED/ACTIVE/EXPIRED, or null if not a member. */
    private String subscriptionStatus;
    private Integer trialSessionsUsed;
    private LocalDateTime subscriptionExpiresAt;
}
