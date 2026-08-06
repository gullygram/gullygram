package com.gullygram.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivePlayerResponse {
    private UUID id;
    private String name;
    private Integer age;
    private String category;
    private List<String> sports;

    public static ActivePlayerResponse from(FamilyMemberResponse member, List<String> sports) {
        return ActivePlayerResponse.builder()
            .id(member.getId())
            .name(member.getName())
            .age(member.getAge())
            .category(member.getCategory())
            .sports(sports)
            .build();
    }
}
