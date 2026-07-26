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
    private List<SportInfo> sports;
    private List<SocietyRef> societies;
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
    public static class SportInfo {
        private UUID id;
        private String sportName;
        private Integer classCount;
        private List<DocumentInfo> documents;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentInfo {
        private UUID id;
        private String documentName;
        private String documentUrl;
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
            .createdAt(profile.getCreatedAt())
            .societies(profile.getSocieties().stream()
                .map(s -> SocietyRef.builder().id(s.getId()).name(s.getName()).build())
                .toList())
            .sports(profile.getSports().stream()
                .map(s -> SportInfo.builder()
                    .id(s.getId())
                    .sportName(s.getSportName())
                    .classCount(s.getClassCount())
                    .documents(s.getDocuments().stream()
                        .map(d -> DocumentInfo.builder()
                            .id(d.getId())
                            .documentName(d.getDocumentName())
                            .documentUrl(d.getDocumentUrl())
                            .build())
                        .toList())
                    .build())
                .toList())
            .build();
    }
}
