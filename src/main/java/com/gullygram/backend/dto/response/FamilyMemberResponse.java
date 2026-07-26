package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.FamilyMember;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FamilyMemberResponse {

    private UUID id;
    private String name;
    private Integer age;
    private String category; // computed from age

    public static FamilyMemberResponse from(FamilyMember m, String category) {
        return FamilyMemberResponse.builder()
            .id(m.getId())
            .name(m.getName())
            .age(m.getAge())
            .category(category)
            .build();
    }
}
