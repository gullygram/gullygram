package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.EnrollmentRequest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** A demo/enroll request as the admin queue shows it. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnrollmentRequestAdminResponse {

    private UUID id;
    private UUID requesterId;
    private String requesterName;
    private String requesterPhone;
    private String sportName;
    private String type;    // DEMO | ENROLL
    private String status;  // PENDING | ACCEPTED | REJECTED | CANCELLED
    private List<MemberInfo> members;
    private LocalDateTime createdAt;
    private LocalDateTime decidedAt;
    private String decisionNote;
    /** Non-null when the request cannot be approved (e.g. the sport was removed). */
    private String blockReason;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MemberInfo {
        private UUID id;
        private String name;
        private Integer age;
        /** Band recomputed live from age, so config changes reflect immediately. */
        private String category;
    }

    public static EnrollmentRequestAdminResponse from(
            EnrollmentRequest request, String requesterName, String requesterPhone,
            java.util.function.IntFunction<String> categoryFor) {
        return from(request, requesterName, requesterPhone, categoryFor, null);
    }

    public static EnrollmentRequestAdminResponse from(
            EnrollmentRequest request, String requesterName, String requesterPhone,
            java.util.function.IntFunction<String> categoryFor, String blockReason) {
        return EnrollmentRequestAdminResponse.builder()
            .id(request.getId())
            .requesterId(request.getUserId())
            .requesterName(requesterName)
            .requesterPhone(requesterPhone)
            .sportName(request.getSportName())
            .type(request.getType().name())
            .status(request.getStatus().name())
            .members(request.getMembers().stream()
                .map(m -> MemberInfo.builder()
                    .id(m.getId())
                    .name(m.getName())
                    .age(m.getAge())
                    .category(categoryFor.apply(m.getAge()))
                    .build())
                .toList())
            .createdAt(request.getCreatedAt())
            .decidedAt(request.getDecidedAt())
            .decisionNote(request.getDecisionNote())
            .blockReason(blockReason)
            .build();
    }
}
