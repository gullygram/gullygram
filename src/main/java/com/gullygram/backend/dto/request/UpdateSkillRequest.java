package com.gullygram.backend.dto.request;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * A coach updating a student's skill state in a batch: the ladder stage and
 * the full set of per-skill bars (each replaces the existing entry of the
 * same name).
 */
@Data
public class UpdateSkillRequest {
    private String currentStage;
    private List<SkillEntry> skills = new ArrayList<>();

    @Data
    public static class SkillEntry {
        private String skillName;
        private Integer level = 0;
        private Integer progressPct = 0;
    }
}
