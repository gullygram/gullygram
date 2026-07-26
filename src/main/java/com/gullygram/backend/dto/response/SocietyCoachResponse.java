package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.CoachProfile;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/** A coach as shown on the society home. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocietyCoachResponse {

    private UUID id;
    private String name;
    private String photoUrl;
    private Integer experienceYears;
    private List<String> sports;

    public static SocietyCoachResponse from(CoachProfile c) {
        return SocietyCoachResponse.builder()
            .id(c.getId())
            .name(c.getName())
            .photoUrl(c.getPhotoUrl())
            .experienceYears(c.getExperienceYears())
            .sports(c.getSports().stream().map(s -> s.getSportName()).toList())
            .build();
    }
}
