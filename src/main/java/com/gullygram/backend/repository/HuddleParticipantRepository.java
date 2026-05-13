package com.gullygram.backend.repository;

import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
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
}
