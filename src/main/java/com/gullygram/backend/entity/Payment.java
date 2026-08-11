package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "payments")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Razorpay order id returned when we create the order (e.g. order_XXX) */
    @Column(name = "razorpay_order_id", unique = true)
    private String razorpayOrderId;

    /** Razorpay payment id sent back by the checkout after success (e.g. pay_XXX) */
    @Column(name = "razorpay_payment_id")
    private String razorpayPaymentId;

    /** Razorpay signature sent back by the checkout — used for verification */
    @Column(name = "razorpay_signature", columnDefinition = "TEXT")
    private String razorpaySignature;

    /** Amount in smallest currency unit (paise for INR). e.g. ₹99 → 9900 */
    @Column(nullable = false)
    private Long amount;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private PaymentStatus status = PaymentStatus.CREATED;

    /** What the user is paying for — e.g. "PRO_MONTHLY", "CIRCLE_&lt;uuid&gt;_MONTHLY" */
    @Column(length = 80)
    private String plan;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum PaymentStatus {
        CREATED,    // Order created on Razorpay, payment not yet done
        SUCCESS,    // Payment verified and confirmed
        FAILED      // Signature mismatch or Razorpay failure
    }
}
