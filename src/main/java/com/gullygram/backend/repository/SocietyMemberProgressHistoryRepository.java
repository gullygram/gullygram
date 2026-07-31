package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyMemberProgressHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SocietyMemberProgressHistoryRepository
        extends JpaRepository<SocietyMemberProgressHistory, UUID> {

    List<SocietyMemberProgressHistory> findBySocietyMemberIdOrderByCreatedAtDesc(UUID societyMemberId);
}
