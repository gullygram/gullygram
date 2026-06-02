package com.gullygram.backend.repository;

import com.gullygram.backend.entity.HuddleSeries;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface HuddleSeriesRepository extends JpaRepository<HuddleSeries, UUID> {
    List<HuddleSeries> findByActiveTrue();

    List<HuddleSeries> findByCircleId(UUID circleId);
}
