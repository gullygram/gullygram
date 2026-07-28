package com.gullygram.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result of adding a member directly. {@code guardianCode} is present only when
 * a fresh claim code was generated (no matching parent account was found), and
 * is shown once so admin can pass it on.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddSocietyMemberResult {

    private SocietyMemberResponse member;
    private String guardianCode;
}
