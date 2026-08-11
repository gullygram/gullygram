package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * One row per tap on a Gullygram link that came in via the
 * {@code ?ref=wa} query string. Inserted by {@code ShareController} when
 * the OG SSR endpoint is hit, before the user is redirected into the SPA.
 *
 * <p>Use the index on {@code (entity_type, entity_id)} to answer
 * "which Huddles drive the most WhatsApp clicks?" and the index on
 * {@code (ref, created_at)} for source attribution rollups.
 */
@Entity
@Table(name = "share_click")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShareClick {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** {@code "circle"} or {@code "huddle"} — kept as a short string for
     *  flexibility; the small set isn't worth a Java enum migration. */
    @Column(name = "entity_type", nullable = false, length = 20)
    private String entityType;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    /** Where the share fired from — {@code "broadcast"}, {@code "rsvp_invite"},
     *  {@code "reminder"}, {@code "circle_invite"}. */
    @Column(nullable = false, length = 40)
    private String ref;

    /** The user who shared the link, if we know them. Often null because the
     *  click happens on someone else's phone where we have no session yet. */
    @Column(name = "sharer_user_id")
    private UUID sharerUserId;

    /** Flipped TRUE by a future attribution job once a signup is matched to
     *  this click. Default FALSE so it's safe to defer attribution work. */
    @Column(name = "became_user", nullable = false)
    @Builder.Default
    private Boolean becameUser = Boolean.FALSE;

    @Column(name = "user_agent", columnDefinition = "TEXT")
    private String userAgent;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
