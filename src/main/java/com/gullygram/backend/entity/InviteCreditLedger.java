package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "invite_credit_ledger")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InviteCreditLedger {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invite_code_id", nullable = false)
    private InviteCode inviteCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "credited_user_id", nullable = false)
    private User creditedUser;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    @Builder.Default
    private boolean redeemed = false;

    @Column(name = "redeemed_at")
    private LocalDateTime redeemedAt;
}
