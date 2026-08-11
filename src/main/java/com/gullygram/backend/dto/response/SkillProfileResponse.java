package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

/** A student's skill state in a batch — the ladder stage plus skill bars. */
@Data
@Builder
public class SkillProfileResponse {
    private UUID userId;
    private String alias;
    private String realName;
    private String currentStage;
    private List<SkillBar> skills;

    @Data
    @Builder
    public static class SkillBar {
        private String skillName;
        private int level;
        private int progressPct;
    }
}
