package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** A challenge plus its live standings for the requesting member. */
@Data
@Builder
public class ChallengeResponse {
    private UUID id;
    private String title;
    private String description;
    private String metric;
    private String reward;
    private String status;
    private String startDate;
    private String endDate;
    private int daysLeft;

    private BigDecimal goalValue;        // personal target (nullable)
    private BigDecimal collectiveGoal;   // club target (nullable)

    private BigDecimal myValue;          // caller's metric total
    private Integer myRank;              // caller's rank (null if not on the board)
    private Integer myPct;               // myValue / goalValue, capped 100 (when goal set)

    private BigDecimal clubTotal;        // sum across members
    private Integer clubPct;             // clubTotal / collectiveGoal, capped 100 (when set)

    private List<Standing> standings;    // ranked desc; top 3 flagged winners
    private List<FlaggedRun> flaggedRuns; // suspicious logs (for owner review)

    @Data
    @Builder
    public static class Standing {
        private int rank;
        private UUID userId;
        private String alias;
        private String realName;
        private BigDecimal value;
        private boolean winner;          // true for top 3
        private boolean flagged;         // true if any of this member's runs is flagged
    }

    @Data
    @Builder
    public static class FlaggedRun {
        private UUID logId;
        private UUID userId;
        private String alias;
        private String realName;
        private BigDecimal distanceKm;
        private String reason;
    }
}
