package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietySessionGrant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SocietySessionGrantRepository extends JpaRepository<SocietySessionGrant, UUID> {

    List<SocietySessionGrant> findBySocietyMemberIdOrderByCreatedAtDesc(UUID societyMemberId);

    /** Granted total for one member. Null when they have never been granted anything. */
    @Query("SELECT SUM(g.sessions) FROM SocietySessionGrant g WHERE g.societyMember.id = :memberId")
    Integer sumForMember(@Param("memberId") UUID memberId);

    /** Granted totals for every member of a sport, so a roster costs one query. */
    @Query("""
        SELECT g.societyMember.id, SUM(g.sessions) FROM SocietySessionGrant g
        WHERE g.societyMember.societySport.id = :sportId
        GROUP BY g.societyMember.id
        """)
    List<Object[]> sumBySportGroupedByMember(@Param("sportId") UUID sportId);

    boolean existsBySocietyMemberSocietySportId(UUID societySportId);
}
