package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * After-action report for a completed huddle. Some fields are viewer-specific
 * (e.g. {@code noShows} is only populated for admins — the huddle creator or
 * circle owner).
 */
@Data
@Builder
public class HuddleReportResponse {

    private UUID huddleId;
    private String title;
    private String circleName;
    private String locationName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    private int totalJoined;
    private int totalCheckedIn;
    private int attendanceRatePercent;

    /** Everyone who checked in, ordered by check-in time (arrivalPosition = 1-based index). */
    private List<Attendee> attendees;

    /** JOINED participants who never checked in. Only populated when the viewer is an admin. */
    private List<Attendee> noShows;

    private boolean viewerIsAdmin;
    private boolean viewerCheckedIn;
    /** The viewer's arrival position if they checked in; null otherwise. */
    private Integer viewerArrivalPosition;

    private int streakDays;
    /** Karma awarded for this huddle; null when not applicable. */
    private Integer karmaAwarded;

    @Data
    @Builder
    public static class Attendee {
        private UUID userId;
        private String alias;
        /** Real name — shown for managed kids (whose alias is auto-generated). */
        private String realName;
        private boolean managed;
        private String avatarUrl;
        private LocalDateTime checkedInAt;
        private Integer arrivalPosition;
        private BigDecimal runDistanceKm;
        private Integer runDurationSeconds;
        private Integer runPaceSecondsPerKm;
        private String runSource;
    }
}
