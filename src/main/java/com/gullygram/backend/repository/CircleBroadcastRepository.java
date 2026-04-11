package com.gullygram.backend.repository;

import com.gullygram.backend.entity.CircleBroadcast;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CircleBroadcastRepository extends JpaRepository<CircleBroadcast, UUID> {
    List<CircleBroadcast> findByCircleIdOrderByCreatedAtDesc(UUID circleId);
}
