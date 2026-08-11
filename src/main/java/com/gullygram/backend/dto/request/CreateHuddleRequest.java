package com.gullygram.backend.dto.request;

import com.gullygram.backend.entity.Huddle;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;

@Data
public class CreateHuddleRequest {
    @NotBlank
    private String title;
    private String description;
    @NotNull
    private Double lat;
    @NotNull
    private Double lon;
    private String locationName;
    @NotNull
    private LocalDateTime startTime;
    @NotNull
    private LocalDateTime endTime;
    @NotNull
    @Min(1)
    private Integer maxParticipants;
    @NotNull
    private Huddle.GenderFilter genderFilter;
    private java.util.UUID circleId;
    /**
     * Optional per-huddle host. If null, the creator is treated as host.
     * Useful for absentee-owner scenarios where one member runs the
     * circle day-to-day while another hosts a specific Saturday.
     */
    private java.util.UUID hostUserId;
    private String photoUrl;
    private String externalLink;
    private BigDecimal entryFee;
    /** Optional saved route — its distance is auto-credited to attendees on completion. */
    private java.util.UUID routeId;
    /** Optional facility (court/pool) — reserves the slot for this session. */
    private java.util.UUID facilityId;
}
