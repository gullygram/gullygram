package com.gullygram.backend.exception;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;

import java.util.List;
import java.util.UUID;

/**
 * Thrown when an admin adds a roster member whose name and age already match
 * someone in this society. Carries the candidates so the UI can offer "add that
 * existing person to this sport instead" rather than silently creating a second
 * account for the same child — the main way duplicate people would creep in.
 *
 * <p>Answered with 409 and the candidate list. The admin can re-submit with
 * {@code force} when the collision is genuine (two different kids, same name
 * and age).
 */
@Getter
public class DuplicateSocietyMemberException extends RuntimeException {

    private final List<Candidate> candidates;

    public DuplicateSocietyMemberException(List<Candidate> candidates) {
        super("Someone with this name and age is already in this society");
        this.candidates = candidates;
    }

    @Data
    @Builder
    @AllArgsConstructor
    public static class Candidate {
        private UUID userId;
        private String name;
        private Integer age;
        private String sportName;
        private String status;
    }
}
