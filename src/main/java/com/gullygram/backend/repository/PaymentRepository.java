package com.gullygram.backend.repository;

import com.gullygram.backend.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByRazorpayOrderId(String razorpayOrderId);

    List<Payment> findByUserIdOrderByCreatedAtDesc(UUID userId);

    /** Successful payments for a set of circle plan strings — academy revenue roll-up. */
    List<Payment> findByStatusAndPlanIn(Payment.PaymentStatus status, Collection<String> plans);
}
