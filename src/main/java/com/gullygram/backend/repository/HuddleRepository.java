package com.gullygram.backend.repository;

import com.gullygram.backend.entity.Huddle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface HuddleRepository extends JpaRepository<Huddle, UUID> {

    @Query("SELECT h FROM Huddle h WHERE h.status = 'OPEN' AND h.endTime > CURRENT_TIMESTAMP AND " +
           "(6371 * acos(cos(radians(:lat)) * cos(radians(h.lat)) * cos(radians(h.lon) - radians(:lon)) + sin(radians(:lat)) * sin(radians(h.lat)))) < :radius " +
           "ORDER BY h.startTime ASC")
    List<Huddle> findNearbyOpenHuddles(@Param("lat") double lat, @Param("lon") double lon, @Param("radius") double radius);

    List<Huddle> findByCreatorId(UUID creatorId);

    @Query("SELECT h FROM Huddle h WHERE h.circle.id = :circleId ORDER BY h.startTime DESC")
    List<Huddle> findByCircleId(@Param("circleId") UUID circleId);

    @Query("SELECT h FROM Huddle h WHERE h.endTime < :now AND h.status = 'OPEN'")
    List<Huddle> findExpiredHuddles(@Param("now") LocalDateTime now);

    @Query("SELECT h FROM Huddle h WHERE h.status = 'OPEN' AND h.endTime > CURRENT_TIMESTAMP AND (LOWER(h.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(h.description) LIKE LOWER(CONCAT('%', :query, '%'))) ORDER BY h.startTime ASC")
    List<Huddle> searchHuddles(@Param("query") String query);

    /**
     * Huddles eligible for the T-2h owner reminder: still OPEN, start_time
     * lands inside the configured pre-start window, and no reminder has fired
     * yet. The partial index from V37 keeps this cheap.
     */
    @Query("SELECT h FROM Huddle h "
            + "WHERE h.status = 'OPEN' "
            + "AND h.reminderSentAt IS NULL "
            + "AND h.startTime >= :from "
            + "AND h.startTime < :to")
    List<Huddle> findHuddlesForReminder(@Param("from") LocalDateTime from,
                                        @Param("to") LocalDateTime to);

    /** Dedup guard for the series generator — has this date already been made? */
    boolean existsBySeriesIdAndStartTimeBetween(UUID seriesId, LocalDateTime from, LocalDateTime to);

    /** OPEN circle sessions starting in a window — for the evening-before parent reminder. */
    @Query("SELECT h FROM Huddle h WHERE h.status = 'OPEN' AND h.circle IS NOT NULL "
            + "AND h.startTime >= :from AND h.startTime < :to")
    List<Huddle> findCircleHuddlesStartingBetween(@Param("from") LocalDateTime from,
                                                  @Param("to") LocalDateTime to);

    /** The next upcoming OPEN session for a batch — drives "next class" on the parent screens. */
    @Query("SELECT h FROM Huddle h WHERE h.circle.id = :circleId AND h.status = 'OPEN' "
            + "AND h.startTime >= :after ORDER BY h.startTime ASC")
    List<Huddle> findUpcomingForCircle(@Param("circleId") UUID circleId, @Param("after") LocalDateTime after);

    /** Today's OPEN sessions across a set of batches — for the coach "Today" hub. */
    @Query("SELECT h FROM Huddle h WHERE h.circle.id IN :circleIds AND h.status = 'OPEN' "
            + "AND h.startTime >= :from AND h.startTime < :to ORDER BY h.startTime ASC")
    List<Huddle> findByCirclesAndStartBetween(@Param("circleIds") List<UUID> circleIds,
                                              @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
