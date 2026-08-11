package com.gullygram.backend.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PaymentOrderResponse {

    /** Razorpay order ID — passed to the checkout SDK */
    private String orderId;

    /** Amount in paise */
    private long amount;

    /** Currency code, e.g. "INR" */
    private String currency;

    /** Razorpay Key ID — safe to expose to the frontend */
    private String keyId;

    /** Plan the user is paying for */
    private String plan;
}
