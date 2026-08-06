package com.gullygram.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FeedItemDto {
    private FeedItemType type;
    private double score; // Urgency Score
    private Object payload; // Polymorphic data (Huddle, CircleSummary, ProofStats)

    public enum FeedItemType {
        HUDDLE,
        CIRCLE_recurr,
        PROOF_OF_LIFE,
        COACH
    }
}
