package com.gullygram.backend.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "circles")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Circle {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @JsonProperty("isPublic")
    @Column(name = "is_public", nullable = false)
    @Builder.Default
    private boolean isPublic = true;

    @Column(name = "banner_url")
    private String bannerUrl;

    /** Who a batch is for: KIDS | ADULTS | ALL. Drives child- vs adult-class grouping. */
    @Column(name = "audience", length = 12)
    @Builder.Default
    private String audience = "KIDS";

    @Column(name = "price_per_month", precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal pricePerMonth = BigDecimal.ZERO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private User createdBy;

    /** Optional umbrella academy. NULL for a standalone solo-coach batch. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "academy_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Academy academy;

    /** Optional program grouping within the academy. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Program program;

    @Column(name = "community_invite_url", length = 500)
    private String communityInviteUrl;

    /** Coach's WhatsApp number for 1-on-1 DMs — visible to trial+ members. */
    @Column(name = "coach_whatsapp_number", length = 20)
    private String coachWhatsappNumber;

    /** Free trial sessions a paid circle grants before payment is required. */
    @Column(name = "trial_sessions_allowed", nullable = false)
    @Builder.Default
    private Integer trialSessionsAllowed = 1;

    @Column(name = "coach_bank_account_holder", length = 120)
    private String coachBankAccountHolder;

    @Column(name = "coach_bank_account_number", length = 40)
    private String coachBankAccountNumber;

    @Column(name = "coach_bank_ifsc", length = 15)
    private String coachBankIfsc;

    /** A circle is paid when it carries a positive monthly price. */
    public boolean isPaid() {
        return pricePerMonth != null && pricePerMonth.compareTo(BigDecimal.ZERO) > 0;
    }

    // Location (for discoverability)
    private Double lat;
    private Double lon;
    
    @Column(length = 12)
    private String geohash;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
