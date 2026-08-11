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

    @Query("SELECT COUNT(ce) FROM ClassEnrollment ce " +
           "WHERE ce.societyClass.id = :classId " +
           "AND ce.status != :status")
    long countByClassIdAndStatusNot(UUID classId, ClassEnrollment.Status status);
}
