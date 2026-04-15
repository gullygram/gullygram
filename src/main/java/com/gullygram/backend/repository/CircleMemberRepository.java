package com.gullygram.backend.repository;

import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CircleMemberRepository extends JpaRepository<CircleMember, UUID> {
    Optional<CircleMember> findByCircleIdAndUserId(UUID circleId, UUID userId);
    List<CircleMember> findByUser(User user);
    List<CircleMember> findByCircleId(UUID circleId);
    boolean existsByCircleIdAndUserId(UUID circleId, UUID userId);
}
