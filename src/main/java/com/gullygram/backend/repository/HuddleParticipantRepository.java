package com.gullygram.backend.repository;

import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface HuddleParticipantRepository extends JpaRepository<HuddleParticipant, UUID> {

    List<HuddleParticipant> findByUser(User user);

    Optional<HuddleParticipant> findByHuddleIdAndUserId(UUID huddleId, UUID userId);

    List<HuddleParticipant> findByHuddleId(UUID huddleId);

    long countByHuddleIdAndStatus(UUID huddleId, HuddleParticipant.ParticipantStatus status);

    boolean existsByHuddleIdAndUserIdAndStatus(UUID huddleId, UUID userId, HuddleParticipant.ParticipantStatus status);

    List<HuddleParticipant> findByHuddleIdAndCheckedInTrue(UUID huddleId);

    long countByHuddleIdAndCheckedInTrue(UUID huddleId);

    /** True if the user has ever RSVP'd to any huddle in the given circle (B1 gate). */
    @Query("SELECT COUNT(p) > 0 FROM HuddleParticipant p "
            + "WHERE p.huddle.circle.id = :circleId "
            + "AND p.user.id = :userId")
    boolean existsByCircleIdAndUserId(
            @Param("circleId") UUID circleId,
            @Param("userId") UUID userId);

    /**
     * Every participant row in this circle's huddles whose huddle ended
     * within the given window. The leaderboard service does the per-lane
     * aggregation (distance sum, pace min, attendance count) in memory —
     * keeps the query simple and lets all four lanes share one DB hit.
     */
    @Query("SELECT p FROM HuddleParticipant p "
            + "WHERE p.huddle.circle.id = :circleId "
            + "AND p.huddle.endTime >= :windowStart "
            + "AND p.huddle.endTime < :windowEnd")
    List<HuddleParticipant> findByCircleAndHuddleEndedBetween(
            @Param("circleId") UUID circleId,
            @Param("windowStart") LocalDateTime windowStart,
            @Param("windowEnd") LocalDateTime windowEnd);

    /**
     * One row per user with their first-ever RSVP and most recent check-in
     * that happened before {@code weekStart}. Drives the Crew leaderboard's
     * "New Face" (first join within last 14d) and "Welcome Back" (no check-in
     * for &gt;14d before this week) label rules in a single round-trip.
     */
    @Query("SELECT p.user.id AS userId, "
            + "MIN(p.joinedAt) AS firstJoin, "
            + "MAX(CASE WHEN p.checkedInAt < :weekStart THEN p.checkedInAt ELSE NULL END) AS lastBefore "
            + "FROM HuddleParticipant p "
            + "WHERE p.user.id IN :userIds "
            + "GROUP BY p.user.id")
    List<UserActivityWindow> findActivityWindows(
            @Param("userIds") Collection<UUID> userIds,
            @Param("weekStart") LocalDateTime weekStart);

    /** Projection used by {@link #findActivityWindows}. */
    interface UserActivityWindow {
        UUID getUserId();
        LocalDateTime getFirstJoin();
        LocalDateTime getLastBefore();
    }
}
