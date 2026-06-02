package com.gullygram.backend.repository;

import com.gullygram.backend.entity.StudentSkillProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface StudentSkillProfileRepository extends JpaRepository<StudentSkillProfile, UUID> {
    Optional<StudentSkillProfile> findByCircleIdAndUserId(UUID circleId, UUID userId);

    List<StudentSkillProfile> findByCircleId(UUID circleId);
}
