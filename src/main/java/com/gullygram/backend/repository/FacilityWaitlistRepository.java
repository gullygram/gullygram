package com.gullygram.backend.repository;

import com.gullygram.backend.entity.FacilityWaitlist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FacilityWaitlistRepository extends JpaRepository<FacilityWaitlist, UUID> {
    List<FacilityWaitlist> findByFacilityIdAndStatusOrderByCreatedAtAsc(UUID facilityId, String status);
    boolean existsByFacilityIdAndUserIdAndStartTimeAndStatus(UUID facilityId, UUID userId, java.time.LocalDateTime startTime, String status);
}
