package com.gullygram.backend.repository;

import com.gullygram.backend.entity.GuardianInvite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GuardianInviteRepository extends JpaRepository<GuardianInvite, UUID> {
    Optional<GuardianInvite> findByCode(String code);

    /** Unclaimed codes, so the roster can keep showing one until a parent links. */
    List<GuardianInvite> findByChildUserIdInAndStatus(
        List<UUID> childUserIds, GuardianInvite.Status status);
}
