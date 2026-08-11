package com.gullygram.backend.repository;

import com.gullygram.backend.entity.StudentSkillHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface StudentSkillHistoryRepository extends JpaRepository<StudentSkillHistory, UUID> {
    List<StudentSkillHistory> findByCircleIdAndUserIdOrderByCreatedAtDesc(UUID circleId, UUID userId);
}
