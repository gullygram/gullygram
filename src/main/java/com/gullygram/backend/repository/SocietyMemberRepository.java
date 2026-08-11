package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyMemberRepository extends JpaRepository<SocietyMember, UUID> {
    Optional<SocietyMember> findBySocietySportIdAndUserId(UUID societySportId, UUID userId);
}
