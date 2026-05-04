package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.PaymentOrderRequest;
import com.gullygram.backend.dto.request.PaymentVerifyRequest;
import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.PaymentOrderResponse;
import com.gullygram.backend.entity.Payment;
import com.gullygram.backend.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /**
     * POST /api/payments/create-order
     * Creates a Razorpay order. Returns orderId + keyId for the frontend checkout.
     */
    @PostMapping("/create-order")
    public ResponseEntity<ApiResponse<PaymentOrderResponse>> createOrder(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody PaymentOrderRequest request) {

        PaymentOrderResponse response = paymentService.createOrder(userDetails.getUsername(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Order created", response));
    }

    /**
     * POST /api/payments/verify
     * Verifies the Razorpay HMAC signature after checkout completes.
     */
    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> verifyPayment(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody PaymentVerifyRequest request) {

        boolean verified = paymentService.verifyPayment(userDetails.getUsername(), request);

        if (verified) {
            return ResponseEntity.ok(
                    ApiResponse.success("Payment verified", Map.of("verified", true)));
        } else {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("Payment verification failed"));
        }
    }

    /**
     * GET /api/payments/history
     * Returns all payments for the authenticated user.
     */
    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<Payment>>> getHistory(
            @AuthenticationPrincipal UserDetails userDetails) {

        List<Payment> history = paymentService.getPaymentHistory(userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Payment history", history));
    }
}
