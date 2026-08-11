package com.gullygram.backend.repository;

import com.gullygram.backend.entity.UserClassEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserClassEnrollmentRepository extends JpaRepository<UserClassEnrollment, UUID> {

    Optional<UserClassEnrollment> findByUserIdAndSocietyClassId(UUID userId, UUID classId);

    List<UserClassEnrollment> findByUserId(UUID userId);

    List<UserClassEnrollment> findByUserIdAndEnrollmentStatus(UUID userId, String enrollmentStatus);

    List<UserClassEnrollment> findBySocietyClassId(UUID classId);

    @Query("""
        SELECT e FROM UserClassEnrollment e
        WHERE e.societyClass.id = :classId AND e.enrollmentStatus = 'ACTIVE'
        """)
    List<UserClassEnrollment> findActiveEnrollmentsByClass(@Param("classId") UUID classId);

    @Query("""
        SELECT e FROM UserClassEnrollment e
        WHERE e.user.id = :userId AND e.enrollmentType = 'AUTO'
        """)
    List<UserClassEnrollment> findAutoEnrollmentsByUser(@Param("userId") UUID userId);

    long countByUserIdAndEnrollmentStatus(UUID userId, String enrollmentStatus);

    long countBySocietyClassIdAndEnrollmentStatus(UUID classId, String enrollmentStatus);
}
