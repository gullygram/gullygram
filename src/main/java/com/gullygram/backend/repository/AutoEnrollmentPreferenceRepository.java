package com.gullygram.backend.repository;

import com.gullygram.backend.entity.AutoEnrollmentPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutoEnrollmentPreferenceRepository extends JpaRepository<AutoEnrollmentPreference, UUID> {

    Optional<AutoEnrollmentPreference> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);
}
