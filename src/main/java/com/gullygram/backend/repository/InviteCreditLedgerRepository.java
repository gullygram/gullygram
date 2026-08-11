package com.gullygram.backend.repository;

import com.gullygram.backend.entity.InviteCreditLedger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface InviteCreditLedgerRepository extends JpaRepository<InviteCreditLedger, UUID> {

    boolean existsByInviteCodeIdAndCreditedUserId(UUID inviteCodeId, UUID creditedUserId);

    @Query("SELECT COUNT(l) FROM InviteCreditLedger l WHERE l.inviteCode.owner.id = :ownerId AND l.redeemed = false")
    long countAvailableCredits(@Param("ownerId") UUID ownerId);
}
