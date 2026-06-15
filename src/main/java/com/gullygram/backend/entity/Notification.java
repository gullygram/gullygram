package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "notification")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private NotificationType type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Column(name = "entity_type", length = 50)
    private String entityType;

    @Column(name = "entity_id")
    private UUID entityId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "is_read", nullable = false)
    private boolean isRead = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public enum NotificationType {
        FRIEND_REQUEST,
        FRIEND_ACCEPT,
        POST_LIKE,
        POST_COMMENT,
        NEW_MESSAGE,
        HUDDLE_NEARBY,
        HUDDLE_CREATED,
        HUDDLE_UPDATE,
        HUDDLE_ENDED,
        /** Sent to the huddle creator/host ~2h before start. The frontend opens
         *  a modal with a pre-filled WhatsApp share so the owner can forward
         *  the reminder to their WhatsApp group. */
        HUDDLE_REMINDER_OWNER,
        /** Parent-facing nudges for a managed kid (kids have no app). */
        CHILD_CHECKED_IN,
        SKILL_LEVEL_UP,
        SESSION_REMINDER,
        MEMBERSHIP
    }
}
