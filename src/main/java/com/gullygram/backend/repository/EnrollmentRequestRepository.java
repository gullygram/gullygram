package com.gullygram.backend.repository;

import com.gullygram.backend.entity.EnrollmentRequest;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
