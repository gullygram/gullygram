package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyClassMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyClassMemberRepository extends JpaRepository<SocietyClassMember, UUID> {

    List<SocietyClassMember> findBySocietyClassId(UUID classId);

    List<SocietyClassMember> findBySocietyMemberId(UUID societyMemberId);

    boolean existsBySocietyClassIdAndSocietyMemberId(UUID classId, UUID societyMemberId);

    Optional<SocietyClassMember> findBySocietyClassIdAndSocietyMemberId(UUID classId, UUID societyMemberId);

    long countBySocietyClassId(UUID classId);

    void deleteBySocietyClassId(UUID classId);
}
