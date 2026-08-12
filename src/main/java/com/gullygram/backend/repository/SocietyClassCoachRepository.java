package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyClassCoach;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyClassCoachRepository extends JpaRepository<SocietyClassCoach, UUID> {

    List<SocietyClassCoach> findBySocietyClassId(UUID classId);

    /** Fetch-joins coach + profile so names survive outside the session (OSIV is off). */
    @Query("SELECT cc FROM SocietyClassCoach cc JOIN FETCH cc.coach u LEFT JOIN FETCH u.profile "
        + "WHERE cc.societyClass.id = :classId")
    List<SocietyClassCoach> findWithCoachBySocietyClassId(@Param("classId") UUID classId);

    /** Batches a coach is assigned to. */
    List<SocietyClassCoach> findByCoachId(UUID coachId);

    boolean existsBySocietyClassIdAndCoachId(UUID classId, UUID coachId);

    Optional<SocietyClassCoach> findBySocietyClassIdAndCoachId(UUID classId, UUID coachId);

    void deleteBySocietyClassId(UUID classId);
}
