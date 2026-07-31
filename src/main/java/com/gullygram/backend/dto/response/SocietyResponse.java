package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.Society;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocietyResponse {

    private UUID id;
    private String name;
    private String fullAddress;
    private String bannerUrl;
    private List<SportInfo> sports;
    private LocalDateTime createdAt;

    /** Enrollment requests awaiting a decision. Null on user-facing reads. */
    private Long pendingRequestCount;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SportInfo {
        private UUID id;
        private String name;
        private String logoUrl;
        private Integer classCount;
        /** Progression ladder in order. Empty means no progression configured. */
        private List<String> stages;
    }

    public static SocietyResponse from(Society society) {
        return from(society, null);
    }

    public static SocietyResponse from(Society society, Long pendingRequestCount) {
        return SocietyResponse.builder()
            .pendingRequestCount(pendingRequestCount)
            .id(society.getId())
            .name(society.getName())
            .fullAddress(society.getFullAddress())
            .bannerUrl(society.getBannerUrl())
            .sports(society.getSports().stream()
                .map(s -> SportInfo.builder()
                    .id(s.getId())
                    .name(s.getName())
                    .logoUrl(s.getLogoUrl())
                    .classCount(s.getClassCount())
                    .stages(s.getStages().stream()
                        .sorted(java.util.Comparator.comparing(
                            com.gullygram.backend.entity.SocietySportStage::getPosition))
                        .map(com.gullygram.backend.entity.SocietySportStage::getName)
                        .toList())
                    .build())
                .toList())
            .createdAt(society.getCreatedAt())
            .build();
    }
}
