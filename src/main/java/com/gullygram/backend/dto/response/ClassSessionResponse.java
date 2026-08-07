package com.gullygram.backend.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public class ClassSessionResponse {
    private UUID id;
    private UUID classId;
    private LocalDate sessionDate;
    private String status;
    private LocalDateTime createdAt;

    public ClassSessionResponse() {}

    public ClassSessionResponse(UUID id, UUID classId, LocalDate sessionDate, String status, LocalDateTime createdAt) {
        this.id = id;
        this.classId = classId;
        this.sessionDate = sessionDate;
        this.status = status;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getClassId() { return classId; }
    public void setClassId(UUID classId) { this.classId = classId; }

    public LocalDate getSessionDate() { return sessionDate; }
    public void setSessionDate(LocalDate sessionDate) { this.sessionDate = sessionDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public static ClassSessionResponseBuilder builder() {
        return new ClassSessionResponseBuilder();
    }

    public static class ClassSessionResponseBuilder {
        private UUID id;
        private UUID classId;
        private LocalDate sessionDate;
        private String status;
        private LocalDateTime createdAt;

        public ClassSessionResponseBuilder id(UUID id) { this.id = id; return this; }
        public ClassSessionResponseBuilder classId(UUID classId) { this.classId = classId; return this; }
        public ClassSessionResponseBuilder sessionDate(LocalDate sessionDate) { this.sessionDate = sessionDate; return this; }
        public ClassSessionResponseBuilder status(String status) { this.status = status; return this; }
        public ClassSessionResponseBuilder createdAt(LocalDateTime createdAt) { this.createdAt = createdAt; return this; }

        public ClassSessionResponse build() {
            return new ClassSessionResponse(id, classId, sessionDate, status, createdAt);
        }
    }
}
