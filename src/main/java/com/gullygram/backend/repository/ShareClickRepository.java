package com.gullygram.backend.repository;

import com.gullygram.backend.entity.ShareClick;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ShareClickRepository extends JpaRepository<ShareClick, UUID> {
}
