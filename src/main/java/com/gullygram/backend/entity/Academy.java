package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * An Academy is the umbrella above many batches (circles). It owns a payout
 * bank account, a coach roster ({@link AcademyStaff}) and optional
 * {@link Program} groupings. A solo coach never needs one — a standalone
 * circle keeps working without an academy.
 */
@Entity
@Table(name = "academies")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Academy {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    @Column(length = 140)
    private String slug;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "banner_url", length = 500)
    private String bannerUrl;

    @Column(length = 40)
    private String category;

    private Double lat;
    private Double lon;

    @Column(length = 12)
    private String geohash;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_user_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User owner;

    // Single payout account at the academy level; batches inherit it.
    @Column(name = "bank_account_holder", length = 120)
    private String bankAccountHolder;

    @Column(name = "bank_account_number", length = 40)
    private String bankAccountNumber;

    @Column(name = "bank_ifsc", length = 15)
    private String bankIfsc;

    /** UPI ID parents pay directly (rendered as a QR on the batch roster) — separate from the bank payout above. */
    @Column(name = "upi_id", length = 80)
    private String upiId;

    @Column(name = "default_whatsapp_number", length = 20)
    private String defaultWhatsappNumber;

    /** The society's community circle — residents are members, facilities live here. */
    @Column(name = "home_circle_id")
    private UUID homeCircleId;

    /** Display name of the residential society (e.g. "Prestige Lakeside Habitat").
     *  Distinct from {@link #name}, which is the academy/program brand. */
    @Column(name = "society_name", length = 120)
    private String societyName;

    @Column(name = "society_banner_url", length = 500)
    private String societyBannerUrl;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
