package com.gullygram.backend.repository;

import com.gullygram.backend.entity.Society;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyRepository extends JpaRepository<Society, UUID> {

    Page<Society> findByDeletedFalse(Pageable pageable);

    java.util.List<Society> findByDeletedFalseOrderByNameAsc();

    Page<Society> findByDeletedFalseAndNameContainingIgnoreCase(String name, Pageable pageable);

    Optional<Society> findByIdAndDeletedFalse(UUID id);

    boolean existsByNameIgnoreCaseAndDeletedFalse(String name);

    long countByDeletedFalse();
}
