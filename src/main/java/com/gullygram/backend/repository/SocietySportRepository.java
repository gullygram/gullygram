package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietySport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface SocietySportRepository extends JpaRepository<SocietySport, UUID> {
}
