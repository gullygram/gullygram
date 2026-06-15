package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.PaymentOrderRequest;
import com.gullygram.backend.dto.request.PaymentVerifyRequest;
import com.gullygram.backend.dto.response.PaymentOrderResponse;
import com.gullygram.backend.entity.Payment;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.PaymentRepository;
import com.gullygram.backend.repository.UserRepository;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final CircleService circleService;
    private final RazorpayClient razorpayClient;
    private final String keySecret;

    @Value("${razorpay.key-id}")
    private String keyId;

    @Value("${razorpay.currency:INR}")
    private String currency;

    public PaymentService(
            PaymentRepository paymentRepository,
            UserRepository userRepository,
            CircleService circleService,
            @Value("${razorpay.key-id}") String keyId,
            @Value("${razorpay.key-secret}") String keySecret) throws RazorpayException {
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.circleService = circleService;
        this.keyId = keyId;
        this.keySecret = keySecret;
        this.razorpayClient = new RazorpayClient(keyId, keySecret);
    }

    /**
     * Creates a Razorpay order and persists a Payment record (CREATED status).
     * Returns the data the frontend needs to open the Razorpay checkout popup.
     */
    @Transactional
    public PaymentOrderResponse createOrder(String userEmail, PaymentOrderRequest request) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found: " + userEmail));

        try {
            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", request.getAmount());       // paise
            orderRequest.put("currency", currency);
            orderRequest.put("receipt", "gg_" + System.currentTimeMillis());
            orderRequest.put("payment_capture", 1);                // auto-capture

            Order razorpayOrder = razorpayClient.orders.create(orderRequest);
            String orderId = razorpayOrder.get("id");

            // Persist CREATED payment record
            Payment payment = Payment.builder()
                    .user(user)
                    .razorpayOrderId(orderId)
                    .amount(request.getAmount())
                    .currency(currency)
                    .status(Payment.PaymentStatus.CREATED)
                    .plan(request.getPlan())
                    .build();
            paymentRepository.save(payment);

            log.info("Created Razorpay order {} for user {} plan {}", orderId, userEmail, request.getPlan());

            return PaymentOrderResponse.builder()
                    .orderId(orderId)
                    .amount(request.getAmount())
                    .currency(currency)
                    .keyId(keyId)
                    .plan(request.getPlan())
                    .build();

        } catch (RazorpayException e) {
            log.error("Failed to create Razorpay order for user {}: {}", userEmail, e.getMessage());
            throw new RuntimeException("Payment gateway error: " + e.getMessage());
        }
    }

    /**
     * Verifies the HMAC-SHA256 signature returned by Razorpay checkout and
     * marks the payment as SUCCESS or FAILED in the DB.
     */
    @Transactional
    public boolean verifyPayment(String userEmail, PaymentVerifyRequest request) {
        Payment payment = paymentRepository.findByRazorpayOrderId(request.getRazorpayOrderId())
                .orElseThrow(() -> new RuntimeException("Order not found: " + request.getRazorpayOrderId()));

        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", request.getRazorpayOrderId());
            attributes.put("razorpay_payment_id", request.getRazorpayPaymentId());
            attributes.put("razorpay_signature", request.getRazorpaySignature());

            Utils.verifyPaymentSignature(attributes, keySecret);

            // Signature is valid — mark SUCCESS
            payment.setRazorpayPaymentId(request.getRazorpayPaymentId());
            payment.setRazorpaySignature(request.getRazorpaySignature());
            payment.setStatus(Payment.PaymentStatus.SUCCESS);
            paymentRepository.save(payment);

            // Route circle subscriptions: plan "CIRCLE_<uuid>_MONTHLY" flips the
            // payer's membership to ACTIVE. A failure here must not undo the
            // verified payment — log loudly so it can be reconciled by hand.
            activateCircleIfApplicable(payment);

            log.info("Payment {} verified successfully for user {}", request.getRazorpayPaymentId(), userEmail);
            return true;

        } catch (RazorpayException e) {
            // Signature mismatch — mark FAILED
            payment.setRazorpayPaymentId(request.getRazorpayPaymentId());
            payment.setStatus(Payment.PaymentStatus.FAILED);
            paymentRepository.save(payment);

            log.warn("Payment verification failed for order {}: {}", request.getRazorpayOrderId(), e.getMessage());
            return false;
        }
    }

    /**
     * Plan formats:
     *   CIRCLE_&lt;circleId&gt;_MONTHLY                       — activate the payer's membership
     *   CIRCLE_&lt;circleId&gt;_CHILD_&lt;childId&gt;_MONTHLY   — parent pays; activate the child's membership
     */
    private void activateCircleIfApplicable(Payment payment) {
        String plan = payment.getPlan();
        if (plan == null || !plan.startsWith("CIRCLE_") || !plan.endsWith("_MONTHLY")) {
            return;
        }
        String middle = plan.substring("CIRCLE_".length(), plan.length() - "_MONTHLY".length());
        try {
            java.util.UUID circleId;
            java.util.UUID memberId;
            int childIdx = middle.indexOf("_CHILD_");
            if (childIdx >= 0) {
                circleId = java.util.UUID.fromString(middle.substring(0, childIdx));
                memberId = java.util.UUID.fromString(middle.substring(childIdx + "_CHILD_".length()));
            } else {
                circleId = java.util.UUID.fromString(middle);
                memberId = payment.getUser().getId();
            }
            circleService.activateCircleSubscription(circleId, memberId);
        } catch (Exception e) {
            log.error("PAYMENT RECONCILE NEEDED — payment {} verified but circle activation failed (plan={}): {}",
                    payment.getId(), plan, e.getMessage());
        }
    }

    /** Returns all payments for the authenticated user (most recent first). */
    public List<Payment> getPaymentHistory(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found: " + userEmail));
        return paymentRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
    }
}
