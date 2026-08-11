package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyClassSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyClassSessionRepository extends JpaRepository<SocietyClassSession, UUID> {

    Optional<SocietyClassSession> findBySocietyClassIdAndSessionDate(UUID societyClassId, LocalDate sessionDate);

    List<SocietyClassSession> findBySocietyClassId(UUID societyClassId);

    List<SocietyClassSession> findBySocietyClassIdAndStatus(UUID societyClassId, String status);

    @Query("""
        SELECT s FROM SocietyClassSession s
        WHERE s.societyClass.id = :classId AND s.sessionDate >= :startDate AND s.sessionDate <= :endDate
        """)
    List<SocietyClassSession> findSessionsBetweenDates(
        @Param("classId") UUID classId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );

    @Query("""
        SELECT s FROM SocietyClassSession s
        WHERE s.societyClass.id = :classId AND s.sessionDate >= CURRENT_DATE
        ORDER BY s.sessionDate ASC
        """)
    List<SocietyClassSession> findUpcomingSessions(@Param("classId") UUID classId);

    List<SocietyClassSession> findBySessionDate(LocalDate sessionDate);
}
