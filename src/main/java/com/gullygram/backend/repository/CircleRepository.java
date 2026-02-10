package com.gullygram.backend.repository;

import com.gullygram.backend.entity.Circle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface CircleRepository extends JpaRepository<Circle, UUID> {
    boolean existsByName(String name);
}
