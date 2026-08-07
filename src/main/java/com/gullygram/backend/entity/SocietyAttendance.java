package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * One attended class: a member was present for a sport on a date. Only presence
 * is ever recorded — absence is the absence of a row — so there is no register
 * and no count of sessions held.
 *
 * <p>Corrections {@link #voidedAt void} rather than delete, keeping "why did my
 * balance not change?" answerable. A partial unique index on
 * {@code (sport, user, date) WHERE voided_at IS NULL} makes double-marking
 * harmless while allowing a voided day to be re-marked.
 */
@Entity
@Table(name = "society_attendance")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"societySport", "user", "session"})
@EqualsAndHashCode(exclude = {"societySport", "user", "session"})
public class SocietyAttendance {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_sport_id", nullable = false)
    private SocietySport societySport;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "session_date", nullable = false)
    private LocalDate sessionDate;

    /**
     * Whether this attendance consumed a prepaid session. Set at write time and
     * never recomputed: a trial session is free, and deriving this from the
     * member's current status would retroactively charge those sessions the day
     * they convert to ENROLLED.
     */
    @Column(name = "consumed_session", nullable = false)
    @Builder.Default
    private Boolean consumedSession = true;

    @Column(name = "marked_by")
    private UUID markedBy;

    @Column(name = "voided_at")
    private LocalDateTime voidedAt;

    @Column(name = "voided_by")
    private UUID voidedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private SocietyClassSession session;

    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private String status = "PRESENT";

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public boolean isLive() {
        return voidedAt == null;
    }

    /** Counts against the member's balance only while live and chargeable. */
    public boolean consumesCredit() {
        return isLive() && Boolean.TRUE.equals(consumedSession);
    }
}
