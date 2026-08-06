package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.CoachProfile;
import com.gullygram.backend.entity.Society;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/** Coach as displayed in the user feed — includes society they coach at. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CoachFeedDto {

    private UUID id;
    private String name;
    private String photoUrl;
    private Integer experienceYears;
    private List<String> sports;
    private String societyName;
    private UUID societyId;
    private Double lat;
    private Double lon;
    private Double distanceKm;

    public static CoachFeedDto from(CoachProfile coach, Society society, List<String> sports, Double distanceKm) {
        return CoachFeedDto.builder()
            .id(coach.getId())
            .name(coach.getName())
            .photoUrl(coach.getPhotoUrl())
            .experienceYears(coach.getExperienceYears())
            .sports(sports)
            .societyName(society.getName())
            .societyId(society.getId())
            .lat(null) // Society doesn't have lat/lon; use front-end user location
            .lon(null)
            .distanceKm(distanceKm)
            .build();
    }
}
