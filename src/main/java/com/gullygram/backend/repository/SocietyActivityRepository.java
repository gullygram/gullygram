package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyActivity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface SocietyActivityRepository extends JpaRepository<SocietyActivity, UUID> {

    Page<SocietyActivity> findBySocietyIdOrderByCreatedAtDesc(UUID societyId, Pageable pageable);

    Page<SocietyActivity> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<SocietyActivity> findBySocietyIdAndUserIdOrderByCreatedAtDesc(UUID societyId, UUID userId, Pageable pageable);
}
