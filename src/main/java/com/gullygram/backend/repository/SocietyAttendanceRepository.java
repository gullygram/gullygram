package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyAttendance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyAttendanceRepository extends JpaRepository<SocietyAttendance, UUID> {

    /** The live (non-voided) mark for one member on one day, if any. */
    @Query("""
        SELECT a FROM SocietyAttendance a
        WHERE a.societySport.id = :sportId AND a.user.id = :userId
          AND a.sessionDate = :date AND a.voidedAt IS NULL
        """)
    Optional<SocietyAttendance> findLive(@Param("sportId") UUID sportId,
                                        @Param("userId") UUID userId,
                                        @Param("date") LocalDate date);

    /** Live marks for a sport on one day — drives the coach's roster screen. */
    @Query("""
        SELECT a FROM SocietyAttendance a
        WHERE a.societySport.id = :sportId AND a.sessionDate = :date AND a.voidedAt IS NULL
        """)
    List<SocietyAttendance> findLiveForSportOnDate(@Param("sportId") UUID sportId,
                                                   @Param("date") LocalDate date);

    /** Live consuming marks per member for a sport — the consumption side of the balance. */
    @Query("""
        SELECT a.user.id, COUNT(a) FROM SocietyAttendance a
        WHERE a.societySport.id = :sportId
          AND a.voidedAt IS NULL AND a.consumedSession = TRUE
        GROUP BY a.user.id
        """)
    List<Object[]> countConsumedBySportGroupedByUser(@Param("sportId") UUID sportId);

    @Query("""
        SELECT COUNT(a) FROM SocietyAttendance a
        WHERE a.societySport.id = :sportId AND a.user.id = :userId
          AND a.voidedAt IS NULL AND a.consumedSession = TRUE
        """)
    long countConsumed(@Param("sportId") UUID sportId, @Param("userId") UUID userId);

    /**
     * Live marks per member regardless of whether they were chargeable. This is
     * "classes attended", which includes free trial sessions — distinct from
     * {@link #countConsumedBySportGroupedByUser}, which drives the balance.
     */
    @Query("""
        SELECT a.user.id, COUNT(a) FROM SocietyAttendance a
        WHERE a.societySport.id = :sportId AND a.voidedAt IS NULL
        GROUP BY a.user.id
        """)
    List<Object[]> countLiveBySportGroupedByUser(@Param("sportId") UUID sportId);

    /** Every live mark for a member in a sport, newest first — history and streaks. */
    @Query("""
        SELECT a FROM SocietyAttendance a
        WHERE a.societySport.id = :sportId AND a.user.id = :userId AND a.voidedAt IS NULL
        ORDER BY a.sessionDate DESC
        """)
    List<SocietyAttendance> findLiveHistory(@Param("sportId") UUID sportId,
                                            @Param("userId") UUID userId);

    /** All live marks for a person across sports — the per-user admin lookup. */
    @Query("""
        SELECT a FROM SocietyAttendance a
        JOIN FETCH a.societySport s
        WHERE a.user.id = :userId AND a.voidedAt IS NULL
        ORDER BY a.sessionDate DESC
        """)
    List<SocietyAttendance> findLiveByUser(@Param("userId") UUID userId);

    /** Including voided, for the admin correction trail on one member+sport. */
    @Query("""
        SELECT a FROM SocietyAttendance a
        WHERE a.societySport.id = :sportId AND a.user.id = :userId
        ORDER BY a.sessionDate DESC, a.createdAt DESC
        """)
    List<SocietyAttendance> findAllForMember(@Param("sportId") UUID sportId,
                                             @Param("userId") UUID userId);

    boolean existsBySocietySportId(UUID societySportId);
}
