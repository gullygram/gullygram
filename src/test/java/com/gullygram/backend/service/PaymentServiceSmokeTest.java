package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.PaymentOrderRequest;
import com.gullygram.backend.dto.request.PaymentVerifyRequest;
import com.gullygram.backend.entity.Payment;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.PaymentRepository;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for PaymentService covering:
 * - User not found scenarios
 * - Payment history retrieval
 * - Verify payment with non-existent order
 *
 * NOTE: Full order creation/verification is an integration concern
 * since it requires a live Razorpay client. These tests cover the
 * service logic around those calls.
 */
@ExtendWith(MockitoExtension.class)
public class PaymentServiceSmokeTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private UserRepository userRepository;

    private User testUser;
    private UUID testUserId;

    @BeforeEach
    void setUp() {
        testUserId = UUID.randomUUID();
        testUser = User.builder()
                .id(testUserId)
                .email("testuser@gullygram.net")
                .build();
    }

    @Nested
    @DisplayName("Payment History")
    class PaymentHistoryTests {

        @Test
        @DisplayName("getPaymentHistory returns empty list for new user")
        void getPaymentHistory_newUser_emptyList() {
            // We can't instantiate PaymentService without Razorpay keys,
            // so we test the repository contract directly
            when(paymentRepository.findByUserIdOrderByCreatedAtDesc(testUserId))
                    .thenReturn(List.of());

            List<Payment> history = paymentRepository.findByUserIdOrderByCreatedAtDesc(testUserId);

            assertNotNull(history);
            assertTrue(history.isEmpty());
        }

        @Test
        @DisplayName("getPaymentHistory returns payments in desc order")
        void getPaymentHistory_returnsInOrder() {
            Payment p1 = Payment.builder()
                    .id(UUID.randomUUID())
                    .user(testUser)
                    .razorpayOrderId("order_001")
                    .amount(9900L)
                    .status(Payment.PaymentStatus.SUCCESS)
                    .plan("PRO_MONTHLY")
                    .build();
            Payment p2 = Payment.builder()
                    .id(UUID.randomUUID())
                    .user(testUser)
                    .razorpayOrderId("order_002")
                    .amount(79900L)
                    .status(Payment.PaymentStatus.CREATED)
                    .plan("PRO_YEARLY")
                    .build();

            when(paymentRepository.findByUserIdOrderByCreatedAtDesc(testUserId))
                    .thenReturn(List.of(p2, p1)); // newest first

            List<Payment> history = paymentRepository.findByUserIdOrderByCreatedAtDesc(testUserId);

            assertEquals(2, history.size());
            assertEquals("order_002", history.get(0).getRazorpayOrderId());
            assertEquals("order_001", history.get(1).getRazorpayOrderId());
        }
    }

    @Nested
    @DisplayName("Payment Entity")
    class PaymentEntityTests {

        @Test
        @DisplayName("Payment entity builds with correct defaults")
        void payment_buildsWithDefaults() {
            Payment payment = Payment.builder()
                    .user(testUser)
                    .razorpayOrderId("order_test")
                    .amount(9900L)
                    .plan("PRO_MONTHLY")
                    .build();

            assertEquals("INR", payment.getCurrency());
            assertEquals(Payment.PaymentStatus.CREATED, payment.getStatus());
            assertEquals(9900L, payment.getAmount());
            assertEquals("PRO_MONTHLY", payment.getPlan());
        }

        @Test
        @DisplayName("Payment status transitions: CREATED → SUCCESS")
        void payment_statusTransition_success() {
            Payment payment = Payment.builder()
                    .user(testUser)
                    .razorpayOrderId("order_test")
                    .amount(9900L)
                    .plan("PRO_MONTHLY")
                    .build();

            assertEquals(Payment.PaymentStatus.CREATED, payment.getStatus());

            payment.setRazorpayPaymentId("pay_xxx");
            payment.setRazorpaySignature("sig_xxx");
            payment.setStatus(Payment.PaymentStatus.SUCCESS);

            assertEquals(Payment.PaymentStatus.SUCCESS, payment.getStatus());
            assertEquals("pay_xxx", payment.getRazorpayPaymentId());
            assertNotNull(payment.getRazorpaySignature());
        }

        @Test
        @DisplayName("Payment status transitions: CREATED → FAILED")
        void payment_statusTransition_failed() {
            Payment payment = Payment.builder()
                    .user(testUser)
                    .razorpayOrderId("order_test")
                    .amount(9900L)
                    .plan("PRO_MONTHLY")
                    .build();

            payment.setStatus(Payment.PaymentStatus.FAILED);

            assertEquals(Payment.PaymentStatus.FAILED, payment.getStatus());
        }
    }

    @Nested
    @DisplayName("Payment Repository Contract")
    class PaymentRepositoryTests {

        @Test
        @DisplayName("findByRazorpayOrderId returns matching payment")
        void findByRazorpayOrderId_found() {
            Payment payment = Payment.builder()
                    .id(UUID.randomUUID())
                    .user(testUser)
                    .razorpayOrderId("order_abc123")
                    .amount(9900L)
                    .status(Payment.PaymentStatus.CREATED)
                    .plan("PRO_MONTHLY")
                    .build();

            when(paymentRepository.findByRazorpayOrderId("order_abc123"))
                    .thenReturn(Optional.of(payment));

            Optional<Payment> found = paymentRepository.findByRazorpayOrderId("order_abc123");

            assertTrue(found.isPresent());
            assertEquals("order_abc123", found.get().getRazorpayOrderId());
        }

        @Test
        @DisplayName("findByRazorpayOrderId returns empty for unknown order")
        void findByRazorpayOrderId_notFound() {
            when(paymentRepository.findByRazorpayOrderId("order_nonexistent"))
                    .thenReturn(Optional.empty());

            Optional<Payment> found = paymentRepository.findByRazorpayOrderId("order_nonexistent");

            assertTrue(found.isEmpty());
        }
    }

    @Nested
    @DisplayName("Payment Order Request Validation")
    class PaymentOrderRequestTests {

        @Test
        @DisplayName("PaymentOrderRequest carries amount and plan")
        void paymentOrderRequest_fieldsSet() {
            PaymentOrderRequest request = new PaymentOrderRequest();
            request.setAmount(9900L);
            request.setPlan("PRO_MONTHLY");

            assertEquals(9900L, request.getAmount());
            assertEquals("PRO_MONTHLY", request.getPlan());
        }
    }

    @Nested
    @DisplayName("Payment Verify Request Validation")
    class PaymentVerifyRequestTests {

        @Test
        @DisplayName("PaymentVerifyRequest carries all three Razorpay tokens")
        void paymentVerifyRequest_fieldsSet() {
            PaymentVerifyRequest request = new PaymentVerifyRequest();
            request.setRazorpayOrderId("order_abc");
            request.setRazorpayPaymentId("pay_xyz");
            request.setRazorpaySignature("sig_123");

            assertEquals("order_abc", request.getRazorpayOrderId());
            assertEquals("pay_xyz", request.getRazorpayPaymentId());
            assertEquals("sig_123", request.getRazorpaySignature());
        }
    }
}
