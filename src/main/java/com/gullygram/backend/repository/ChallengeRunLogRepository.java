package com.gullygram.backend.repository;

import com.gullygram.backend.entity.ChallengeRunLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChallengeRunLogRepository extends JpaRepository<ChallengeRunLog, UUID> {
    List<ChallengeRunLog> findByChallengeId(UUID challengeId);
}
