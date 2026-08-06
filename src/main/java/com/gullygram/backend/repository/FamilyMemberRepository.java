package com.gullygram.backend.repository;

import com.gullygram.backend.entity.FamilyMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FamilyMemberRepository extends JpaRepository<FamilyMember, UUID> {

    List<FamilyMember> findByUserIdOrderByCreatedAtAsc(UUID userId);

    Optional<FamilyMember> findByManagedUserIdAndUserId(UUID managedUserId, UUID userId);
}
