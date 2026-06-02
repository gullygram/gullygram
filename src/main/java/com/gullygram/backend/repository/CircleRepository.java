package com.gullygram.backend.repository;

import com.gullygram.backend.entity.Circle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface CircleRepository extends JpaRepository<Circle, UUID> {
    boolean existsByName(String name);

    @Query("SELECT c FROM Circle c WHERE LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.description) LIKE LOWER(CONCAT('%', :query, '%')) ORDER BY c.createdAt DESC")
    List<Circle> searchCircles(@Param("query") String query);

    /** All batches under an academy (the owner roll-up). */
    List<Circle> findByAcademyId(UUID academyId);

    /** Batches owned by a user — drives a solo coach's "my batches" roll-up. */
    List<Circle> findByCreatedById(UUID userId);
}
