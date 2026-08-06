package com.gullygram.backend.repository;

import com.gullygram.backend.entity.CoachProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/** Coaches assigned to a society, via the coach_societies join. */
@Repository
public interface CoachSocietyRepository extends JpaRepository<CoachProfile, UUID> {

    @Query("select c from CoachProfile c join c.societies s where s.id = :societyId and c.user.status = 'ACTIVE'")
    List<CoachProfile> findCoachesBySocietyId(@Param("societyId") UUID societyId);
}
