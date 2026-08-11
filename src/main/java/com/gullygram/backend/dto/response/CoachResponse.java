package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.CoachProfile;
import com.gullygram.backend.entity.User;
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
public class CoachResponse {

    private UUID id;         // coach profile id
    private UUID userId;     // login account id
    private String name;
    private String email;
    private String photoUrl;
    private Integer experienceYears;
    private String status;   // ACTIVE | SUSPENDED (login account status)
    private List<SocietyRef> societies;
    private List<TaggedSport> sports;      // society sports this coach is tagged to
    private List<DocumentInfo> documents;  // coach-level certifications
    private LocalDateTime createdAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SocietyRef {
        private UUID id;
        private String name;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TaggedSport {
        private UUID id;          // society sport id
        private String name;
        private String logoUrl;
        private UUID societyId;
        private String societyName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentInfo {
        private UUID id;
        private String name;
        private String url;
    }

    public static CoachResponse from(CoachProfile profile, User user) {
        return CoachResponse.builder()
            .id(profile.getId())
            .userId(user.getId())
            .name(profile.getName())
            .email(user.getEmail())
            .photoUrl(profile.getPhotoUrl())
            .experienceYears(profile.getExperienceYears())
            .status(user.getStatus().name())
            .societies(profile.getSocieties().stream()
                .map(s -> SocietyRef.builder().id(s.getId()).name(s.getName()).build())
                .toList())
            .sports(profile.getTaggedSports().stream()
                .map(s -> TaggedSport.builder()
                    .id(s.getId())
                    .name(s.getName())
                    .logoUrl(s.getLogoUrl())
                    .societyId(s.getSociety() != null ? s.getSociety().getId() : null)
                    .societyName(s.getSociety() != null ? s.getSociety().getName() : null)
                    .build())
                .toList())
            .documents(profile.getDocuments().stream()
                .map(d -> DocumentInfo.builder()
                    .id(d.getId())
                    .name(d.getName())
                    .url(d.getUrl())
                    .build())
                .toList())
            .createdAt(profile.getCreatedAt())
            .build();
    }
}
