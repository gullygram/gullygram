package com.gullygram.backend.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.gullygram.backend.entity.Huddle;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class HuddleResponse {
    private UUID id;
    private AuthorView creator;
    private String title;
    private String description;
    private Double lat;
    private Double lon;
    private String locationName;
    private Double distanceKm;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Huddle.HuddleStatus status;
    private Integer maxParticipants;
    private Integer currentParticipants;
    private Integer checkedInCount;
    private Huddle.GenderFilter genderFilter;
    
    @JsonProperty("isJoined")
    private boolean isJoined;
    
    private LocalDateTime createdAt;
    
    private String photoUrl;
    private String externalLink;
    private UUID circleId;
    private String circleName;
    private UUID circleOwnerId;
    private boolean viewerIsCircleAdminOrOwner;
    /** Operational host for this huddle (null when host == creator). */
    private UUID hostId;
    private String hostAlias;
    private BigDecimal entryFee;

    // Attached route (for map display + auto-credit)
    private UUID routeId;
    private String routeName;
    private BigDecimal routeDistanceKm;
    private String routePath; // JSON array of [lat,lon] points
}
