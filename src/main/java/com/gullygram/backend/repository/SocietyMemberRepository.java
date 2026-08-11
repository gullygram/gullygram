package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyMember;
import com.gullygram.backend.entity.SocietySport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyMemberRepository extends JpaRepository<SocietyMember, UUID> {
    Optional<SocietyMember> findBySocietySportIdAndUserId(UUID societySportId, UUID userId);

    @Query("SELECT sm.societySport FROM SocietyMember sm WHERE sm.user.id = :userId AND sm.status != 'INACTIVE'")
    List<SocietySport> findActiveSportsByUserId(UUID userId);
}
