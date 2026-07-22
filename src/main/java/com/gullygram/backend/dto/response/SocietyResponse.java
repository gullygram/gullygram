package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.Society;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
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
    private LocalDateTime createdAt;

    public static SocietyResponse from(Society society) {
        return SocietyResponse.builder()
            .id(society.getId())
            .name(society.getName())
            .fullAddress(society.getFullAddress())
            .bannerUrl(society.getBannerUrl())
            .createdAt(society.getCreatedAt())
            .build();
    }
}
