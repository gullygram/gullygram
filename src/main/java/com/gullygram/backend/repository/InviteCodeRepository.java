package com.gullygram.backend.repository;

import com.gullygram.backend.entity.InviteCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface InviteCodeRepository extends JpaRepository<InviteCode, UUID> {

    Optional<InviteCode> findByCode(String code);

    Optional<InviteCode> findByOwnerIdAndCircleId(UUID ownerId, UUID circleId);

    boolean existsByCode(String code);
}
