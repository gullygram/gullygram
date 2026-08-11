package com.gullygram.backend.repository;

import com.gullygram.backend.entity.LoginOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface LoginOtpRepository extends JpaRepository<LoginOtp, UUID> {

    Optional<LoginOtp> findTopByUserIdAndVerifiedFalseAndExpiresAtAfterOrderByCreatedAtDesc(
        UUID userId, LocalDateTime now
    );

    List<LoginOtp> findByUserIdAndCreatedAtAfter(UUID userId, LocalDateTime after);
}
