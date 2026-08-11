package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyClass;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyClassRepository extends JpaRepository<SocietyClass, UUID> {
    Optional<SocietyClass> findByIdAndDeletedFalse(UUID id);
    List<SocietyClass> findByCoachIdAndDeletedFalse(UUID coachId);
    List<SocietyClass> findBySocietySportIdAndDeletedFalse(UUID sportId);
}
