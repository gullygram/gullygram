package com.gullygram.backend.repository;

import com.gullygram.backend.entity.SocietyMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SocietyMemberRepository extends JpaRepository<SocietyMember, UUID> {

    Optional<SocietyMember> findBySocietySportIdAndUserId(UUID societySportId, UUID userId);

    boolean existsBySocietySportIdAndStatusNot(UUID societySportId, SocietyMember.Status status);

    /**
     * Every roster row in a society, whatever the sport or status. Sport, status
     * and name filters are applied in the service rather than here: a society
     * roster is small, and optional predicates in JPQL mean passing null
     * enum/UUID parameters, which Postgres cannot always type.
     */
    @Query("""
        SELECT m FROM SocietyMember m
        JOIN FETCH m.societySport s
        JOIN FETCH m.user u
        LEFT JOIN FETCH u.profile
        WHERE s.society.id = :societyId
        ORDER BY s.name ASC, m.joinedAt DESC
        """)
    List<SocietyMember> findBySociety(@Param("societyId") UUID societyId);

    /**
     * The caller's own roster rows in a society plus those of everyone they
     * manage. Drives the per-sport button state, which has to account for the
     * fact that rosters hold the children, not the requesting parent.
     *
     * <p>{@code managedBy} is joined explicitly with LEFT JOIN — writing it as
     * the path {@code m.user.managedBy.id} would make Hibernate emit an inner
     * join and silently drop members who have no guardian, including the
     * caller's own rows.
     */
    @Query("""
        SELECT m FROM SocietyMember m
        JOIN FETCH m.societySport s
        JOIN m.user u
        LEFT JOIN u.managedBy g
        WHERE s.society.id = :societyId
          AND m.status <> :excluded
          AND (u.id = :userId OR g.id = :userId)
        """)
    List<SocietyMember> findForUserAndManagedExcluding(@Param("societyId") UUID societyId,
                                                       @Param("userId") UUID userId,
                                                       @Param("excluded") SocietyMember.Status excluded);

    /** Active roster rows for the caller and everyone they manage. */
    default List<SocietyMember> findForUserAndManaged(UUID societyId, UUID userId) {
        return findForUserAndManagedExcluding(societyId, userId, SocietyMember.Status.INACTIVE);
    }

    /** Every roster row for one person, across societies — the child progress view. */
    @Query("""
        SELECT m FROM SocietyMember m
        JOIN FETCH m.societySport s
        JOIN FETCH s.society
        WHERE m.user.id = :userId
        """)
    List<SocietyMember> findByUserId(@Param("userId") UUID userId);

    /** Get all active sports for a user (for auto-enrollment). */
    @Query("""
        SELECT sm.societySport FROM SocietyMember sm
        WHERE sm.user.id = :userId AND sm.status != 'INACTIVE'
        """)
    List<com.gullygram.backend.entity.SocietySport> findActiveSportsByUserId(@Param("userId") UUID userId);
}
