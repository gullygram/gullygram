package com.gullygram.backend.repository;

import com.gullygram.backend.entity.ClassEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClassEnrollmentRepository extends JpaRepository<ClassEnrollment, UUID> {

    Optional<ClassEnrollment> findByUserIdAndSocietyClassId(UUID userId, UUID classId);

    List<ClassEnrollment> findByUserId(UUID userId);

    @Query("SELECT ce FROM ClassEnrollment ce " +
           "JOIN ce.societyClass sc " +
           "WHERE ce.user.id = :userId " +
           "AND sc.societyId = :societyId " +
           "AND ce.status != 'CANCELLED'")
    List<ClassEnrollment> findActiveEnrollmentsByUserAndSociety(UUID userId, UUID societyId);

    @Query("SELECT ce FROM ClassEnrollment ce " +
           "JOIN ce.societyClass sc " +
           "WHERE ce.user.id = :userId " +
           "AND CAST(sc.dayOfWeek AS string) IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')")
    List<ClassEnrollment> findUpcomingEnrollments(UUID userId);

    long countByUserIdAndStatus(UUID userId, ClassEnrollment.Status status);

    long countByClassIdAndStatusNot(UUID classId, ClassEnrollment.Status status);
}
