package com.gullygram.backend.dto.request;

import lombok.Data;

/**
 * Owner-only: sets the academy's payment settings once so batches inherit them.
 * All fields optional and merged (blank fields leave the existing value untouched) —
 * a coach may set only a UPI ID, only bank payout details, or both.
 */
@Data
public class UpdateBankDetailsRequest {
    private String bankAccountHolder;
    private String bankAccountNumber;
    private String bankIfsc;

    /** e.g. "coachname@okhdfcbank" — parents pay this directly via a QR code. */
    private String upiId;
}
