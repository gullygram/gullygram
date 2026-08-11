package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyMemberProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyMemberProgressRepository extends JpaRepository<SocietyMemberProgress, UUID> {

    Optional<SocietyMemberProgress> findBySocietyMemberId(UUID societyMemberId);

    /** Progress for every member of a sport, so the coach roster costs one query. */
    @Query("""
        SELECT p FROM SocietyMemberProgress p
        WHERE p.societyMember.societySport.id = :sportId
        """)
    List<SocietyMemberProgress> findBySportId(@Param("sportId") UUID sportId);
}
