package com.gullygram.backend.repository;

import com.gullygram.backend.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    Page<User> findByRole(User.Role role, Pageable pageable);

    /** Every user in a role — used to fan operational alerts out to admins. */
    List<User> findAllByRole(User.Role role);

    /**
     * Split real accounts from credential-less child profiles. "Managed" is
     * defined the same way as {@link User#isManagedKid()} — no email, no phone,
     * no password — rather than by {@code managed_by} being set, so a child whose
     * parent hasn't claimed them yet still counts as managed.
     */
    @Query("""
        SELECT u FROM User u
        WHERE (:managed = TRUE AND u.email IS NULL AND u.phone IS NULL AND u.passwordHash IS NULL)
           OR (:managed = FALSE AND (u.email IS NOT NULL OR u.phone IS NOT NULL OR u.passwordHash IS NOT NULL))
        """)
    Page<User> findByManaged(@Param("managed") boolean managed, Pageable pageable);

    @Query("""
        SELECT u FROM User u
        WHERE u.role = :role
          AND ((:managed = TRUE AND u.email IS NULL AND u.phone IS NULL AND u.passwordHash IS NULL)
            OR (:managed = FALSE AND (u.email IS NOT NULL OR u.phone IS NOT NULL OR u.passwordHash IS NOT NULL)))
        """)
    Page<User> findByRoleAndManaged(@Param("role") User.Role role,
                                    @Param("managed") boolean managed, Pageable pageable);

    Optional<User> findByPhone(String phone);

    /** Managed children owned by a parent (guardian). */
    List<User> findByManagedById(UUID parentId);

    Optional<User> findByEmailVerificationToken(String token);

    Optional<User> findByPasswordResetToken(String token);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("UPDATE User u SET u.karmaScore = :newScore WHERE u.id = :userId")
    void updateKarmaScore(UUID userId, Integer newScore);

    /**
     * Users whose streak is still &gt; 0 but whose last action is older than
     * {@code cutoff}. The partial index in V30 keeps this query cheap.
     */
    @org.springframework.data.jpa.repository.Query(
        "SELECT u FROM User u WHERE u.streakCount > 0 AND u.streakLastActionDate < :cutoff")
    List<User> findUsersWithStreakLastActionBefore(LocalDate cutoff);
}
