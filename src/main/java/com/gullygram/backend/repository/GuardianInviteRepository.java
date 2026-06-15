package com.gullygram.backend.repository;

import com.gullygram.backend.entity.GuardianInvite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface GuardianInviteRepository extends JpaRepository<GuardianInvite, UUID> {
    Optional<GuardianInvite> findByCode(String code);
}
