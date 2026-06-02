package com.gullygram.backend.repository;

import com.gullygram.backend.entity.AcademyStaff;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AcademyStaffRepository extends JpaRepository<AcademyStaff, UUID> {
    List<AcademyStaff> findByAcademyId(UUID academyId);

    List<AcademyStaff> findByUserId(UUID userId);

    Optional<AcademyStaff> findByAcademyIdAndUserId(UUID academyId, UUID userId);

    boolean existsByAcademyIdAndUserId(UUID academyId, UUID userId);
}
