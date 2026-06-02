package com.gullygram.backend.repository;

import com.gullygram.backend.entity.CircleChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CircleChallengeRepository extends JpaRepository<CircleChallenge, UUID> {

    Optional<CircleChallenge> findFirstByCircleIdAndStatusOrderByStartDateDesc(
            UUID circleId, CircleChallenge.Status status);

    List<CircleChallenge> findByCircleIdOrderByStartDateDesc(UUID circleId);
}
