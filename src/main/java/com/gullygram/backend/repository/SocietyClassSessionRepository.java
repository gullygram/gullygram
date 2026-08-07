package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyClassSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyClassSessionRepository extends JpaRepository<SocietyClassSession, UUID> {
    Optional<SocietyClassSession> findBySocietyClassIdAndSessionDate(UUID societyClassId, LocalDate sessionDate);

    List<SocietyClassSession> findBySocietyClassIdAndSessionDateBetween(UUID societyClassId, LocalDate startDate, LocalDate endDate);

    List<SocietyClassSession> findBySocietyClassIdOrderBySessionDateDesc(UUID societyClassId);

    List<SocietyClassSession> findBySessionDate(LocalDate sessionDate);
}
