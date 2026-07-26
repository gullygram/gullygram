package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Create/update a "My Family" member. */
@Data
public class FamilyMemberRequest {

    @NotBlank(message = "Name is required")
    @Size(min = 1, max = 100)
    private String name;

    @NotNull(message = "Age is required")
    @Min(value = 0, message = "Age must be 0 or more")
    @Max(value = 150, message = "Age must be realistic")
    private Integer age;
}
