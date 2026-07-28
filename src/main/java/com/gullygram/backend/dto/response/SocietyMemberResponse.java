package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.SocietyMember;
import com.gullygram.backend.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/** One person on a society's roster for a sport. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocietyMemberResponse {

    private UUID id;
    private UUID userId;
    private String name;
    private Integer age;
    private String category;
    private UUID societySportId;
    private String sportName;
    private String status;  // TRIAL | ENROLLED | INACTIVE
    private String source;  // REQUEST | ADMIN

    /** True when this person has no login of their own. */
    private boolean managedAccount;
    /** True once a guardian is linked — an unlinked managed member has nobody watching. */
    private boolean guardianLinked;
    /** Outstanding claim code, so admin can re-share it. Null once claimed. */
    private String guardianCode;

    private LocalDateTime joinedAt;

    public static SocietyMemberResponse from(SocietyMember member,
                                             String category,
                                             String guardianCode) {
        User user = member.getUser();
        String name = user.getProfile() != null ? user.getProfile().getRealName() : null;
        return SocietyMemberResponse.builder()
            .id(member.getId())
            .userId(user.getId())
            .name(name)
            .age(member.getAge())
            .category(category)
            .societySportId(member.getSocietySport().getId())
            .sportName(member.getSocietySport().getName())
            .status(member.getStatus().name())
            .source(member.getSource().name())
            .managedAccount(user.isManagedKid())
            .guardianLinked(user.getManagedBy() != null)
            .guardianCode(guardianCode)
            .joinedAt(member.getJoinedAt())
            .build();
    }
}
