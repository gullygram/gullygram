package com.gullygram.backend.repository;

import com.gullygram.backend.entity.EnrollmentRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface EnrollmentRequestRepository extends JpaRepository<EnrollmentRequest, UUID> {

    List<EnrollmentRequest> findByUserIdAndSocietyId(UUID userId, UUID societyId);

    boolean existsByUserIdAndSocietyIdAndSportNameAndType(
        UUID userId, UUID societyId, String sportName, EnrollmentRequest.Type type);

    boolean existsByUserIdAndSocietyIdAndSportNameAndTypeAndStatus(
        UUID userId, UUID societyId, String sportName,
        EnrollmentRequest.Type type, EnrollmentRequest.Status status);

    // ── admin queue ──

    List<EnrollmentRequest> findBySocietyIdOrderByCreatedAtDesc(UUID societyId);

    List<EnrollmentRequest> findBySocietyIdAndStatusOrderByCreatedAtDesc(
        UUID societyId, EnrollmentRequest.Status status);

    long countBySocietyIdAndStatus(UUID societyId, EnrollmentRequest.Status status);

    @Query("""
        SELECT r.societyId, COUNT(r) FROM EnrollmentRequest r
        WHERE r.status = :status GROUP BY r.societyId
        """)
    List<Object[]> countByStatusGroupedBySociety(@Param("status") EnrollmentRequest.Status status);
}
