package com.gullygram.backend.repository;

import com.gullygram.backend.entity.CircleMoment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CircleMomentRepository extends JpaRepository<CircleMoment, UUID> {
    List<CircleMoment> findByCircleIdOrderByCreatedAtDesc(UUID circleId);
}
