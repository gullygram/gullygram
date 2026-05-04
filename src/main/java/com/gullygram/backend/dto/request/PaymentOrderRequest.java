package com.gullygram.backend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PaymentOrderRequest {

    /**
     * Amount in paise (smallest INR unit).
     * e.g. ₹99 → 9900
     */
    @Min(value = 100, message = "Amount must be at least ₹1 (100 paise)")
    private long amount;

    /**
     * Plan identifier, e.g. "PRO_MONTHLY", "PRO_YEARLY", "CIRCLE_BOOST"
     */
    @NotBlank(message = "Plan is required")
    private String plan;
}
