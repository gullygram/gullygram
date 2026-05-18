package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateCircleRequest;
import com.gullygram.backend.dto.response.CircleResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.CircleMember.SubscriptionStatus;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the paid-circle subscription lifecycle:
 * - createCircle: paid validation (WhatsApp + bank), trial clamp, free strips paid fields
 * - joinCircle: paid circle → TRIAL, free circle → FREE
 * - activateCircleSubscription: fresh activation, renewal extension, missing membership
 * - mapToResponse: community-invite gating by subscription status
 */
@ExtendWith(MockitoExtension.class)
class CircleServicePaidTest {

    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private MessageService messageService;
    @Mock private com.gullygram.backend.repository.CircleBroadcastRepository circleBroadcastRepository;
    @Mock private com.gullygram.backend.repository.CircleMomentRepository circleMomentRepository;
    @Mock private PushNotificationService pushNotificationService;
    @Mock private HuddleParticipantRepository huddleParticipantRepository;

    @InjectMocks private CircleService circleService;

    private User owner;
    private User joiner;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(UUID.randomUUID()).build();
        joiner = User.builder().id(UUID.randomUUID()).build();
    }

    private CreateCircleRequest paidRequest() {
        CreateCircleRequest r = new CreateCircleRequest();
        r.setName("Whitefield AI Builders");
        r.setDescription("Weekly build sessions");
        r.setPublic(true);
        r.setLat(12.97);
        r.setLon(77.75);
        r.setPricePerMonth(new BigDecimal("500"));
        r.setCoachWhatsappNumber("+919812345678");
        r.setCoachBankAccountHolder("Rupesh");
        r.setCoachBankAccountNumber("123456789012");
        r.setCoachBankIfsc("HDFC0001234");
        r.setTrialSessionsAllowed(2);
        return r;
    }

    // ─────────────────────────────────────────────
    //  CREATE — PAID VALIDATION
    // ─────────────────────────────────────────────

    @Nested
    @DisplayName("Create paid circle")
    class CreatePaidCircle {

        @Test
        @DisplayName("Paid circle without WhatsApp number is rejected")
        void paidCircle_missingWhatsapp_throws() {
            CreateCircleRequest r = paidRequest();
            r.setCoachWhatsappNumber(null);
            when(circleRepository.existsByName(any())).thenReturn(false);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.createCircle(owner, r));
            assertTrue(ex.getMessage().toLowerCase().contains("whatsapp"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("Paid circle without bank details is rejected")
        void paidCircle_missingBank_throws() {
            CreateCircleRequest r = paidRequest();
            r.setCoachBankAccountNumber("  ");
            when(circleRepository.existsByName(any())).thenReturn(false);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.createCircle(owner, r));
            assertTrue(ex.getMessage().toLowerCase().contains("bank"));
        }

        @Test
        @DisplayName("Valid paid circle persists coach config and owner is ACTIVE")
        void paidCircle_valid_persistsConfig() {
            CreateCircleRequest r = paidRequest();
            when(circleRepository.existsByName(any())).thenReturn(false);
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> {
                Circle c = inv.getArgument(0);
                c.setId(UUID.randomUUID());
                return c;
            });
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            circleService.createCircle(owner, r);

            ArgumentCaptor<Circle> circleCaptor = ArgumentCaptor.forClass(Circle.class);
            verify(circleRepository).save(circleCaptor.capture());
            Circle saved = circleCaptor.getValue();
            assertTrue(saved.isPaid());
            assertEquals("+919812345678", saved.getCoachWhatsappNumber());
            assertEquals("HDFC0001234", saved.getCoachBankIfsc());
            assertEquals(2, saved.getTrialSessionsAllowed());

            ArgumentCaptor<CircleMember> memberCaptor = ArgumentCaptor.forClass(CircleMember.class);
            verify(circleMemberRepository).save(memberCaptor.capture());
            assertEquals(SubscriptionStatus.ACTIVE, memberCaptor.getValue().getSubscriptionStatus());
        }

        @Test
        @DisplayName("Trial sessions are clamped to the 0–3 range")
        void paidCircle_trialClamped() {
            CreateCircleRequest r = paidRequest();
            r.setTrialSessionsAllowed(99);
            when(circleRepository.existsByName(any())).thenReturn(false);
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            circleService.createCircle(owner, r);

            ArgumentCaptor<Circle> captor = ArgumentCaptor.forClass(Circle.class);
            verify(circleRepository).save(captor.capture());
            assertEquals(3, captor.getValue().getTrialSessionsAllowed());
        }

        @Test
        @DisplayName("Free circle strips any supplied paid fields")
        void freeCircle_stripsPaidFields() {
            CreateCircleRequest r = paidRequest();
            r.setPricePerMonth(BigDecimal.ZERO); // free, but paid fields still set
            when(circleRepository.existsByName(any())).thenReturn(false);
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            circleService.createCircle(owner, r);

            ArgumentCaptor<Circle> captor = ArgumentCaptor.forClass(Circle.class);
            verify(circleRepository).save(captor.capture());
            Circle saved = captor.getValue();
            assertFalse(saved.isPaid());
            assertNull(saved.getCoachWhatsappNumber());
            assertNull(saved.getCoachBankAccountNumber());
        }
    }

    // ─────────────────────────────────────────────
    //  JOIN — STATUS BRANCHING
    // ─────────────────────────────────────────────

    @Nested
    @DisplayName("Join circle status branching")
    class JoinStatus {

        @Test
        @DisplayName("Joining a paid circle lands the member in TRIAL")
        void joinPaidCircle_trialStatus() {
            UUID circleId = UUID.randomUUID();
            Circle paid = Circle.builder().id(circleId).name("Paid").isPublic(true)
                    .pricePerMonth(new BigDecimal("500")).createdBy(owner).build();
            when(circleRepository.findById(circleId)).thenReturn(Optional.of(paid));
            when(circleMemberRepository.findByCircleIdAndUserId(circleId, joiner.getId()))
                    .thenReturn(Optional.empty());
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            circleService.joinCircle(joiner, circleId);

            ArgumentCaptor<CircleMember> captor = ArgumentCaptor.forClass(CircleMember.class);
            verify(circleMemberRepository).save(captor.capture());
            assertEquals(SubscriptionStatus.TRIAL, captor.getValue().getSubscriptionStatus());
        }

        @Test
        @DisplayName("Joining a free circle lands the member in FREE")
        void joinFreeCircle_freeStatus() {
            UUID circleId = UUID.randomUUID();
            Circle free = Circle.builder().id(circleId).name("Free").isPublic(true)
                    .pricePerMonth(BigDecimal.ZERO).createdBy(owner).build();
            when(circleRepository.findById(circleId)).thenReturn(Optional.of(free));
            when(circleMemberRepository.findByCircleIdAndUserId(circleId, joiner.getId()))
                    .thenReturn(Optional.empty());
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            circleService.joinCircle(joiner, circleId);

            ArgumentCaptor<CircleMember> captor = ArgumentCaptor.forClass(CircleMember.class);
            verify(circleMemberRepository).save(captor.capture());
            assertEquals(SubscriptionStatus.FREE, captor.getValue().getSubscriptionStatus());
        }
    }

    // ─────────────────────────────────────────────
    //  ACTIVATE SUBSCRIPTION
    // ─────────────────────────────────────────────

    @Nested
    @DisplayName("Activate circle subscription")
    class ActivateSubscription {

        @Test
        @DisplayName("Fresh activation flips TRIAL_EXPIRED → ACTIVE with ~30-day expiry")
        void activate_freshFromTrialExpired() {
            UUID circleId = UUID.randomUUID();
            Circle paid = Circle.builder().id(circleId).name("Paid").isPublic(true)
                    .pricePerMonth(new BigDecimal("500")).createdBy(owner).build();
            CircleMember member = CircleMember.builder()
                    .circle(paid).user(joiner)
                    .subscriptionStatus(SubscriptionStatus.TRIAL_EXPIRED)
                    .build();
            when(circleMemberRepository.findByCircleIdAndUserId(circleId, joiner.getId()))
                    .thenReturn(Optional.of(member));
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            LocalDateTime before = LocalDateTime.now();
            circleService.activateCircleSubscription(circleId, joiner.getId());

            assertEquals(SubscriptionStatus.ACTIVE, member.getSubscriptionStatus());
            assertNotNull(member.getSubscriptionExpiresAt());
            assertTrue(member.getSubscriptionExpiresAt().isAfter(before.plusDays(29)));
            assertTrue(member.getSubscriptionExpiresAt().isBefore(before.plusDays(31)));
            // member + owner notified (owner != joiner)
            verify(pushNotificationService).sendPushToUser(eq(joiner.getId()), any(), any(), any());
            verify(pushNotificationService).sendPushToUser(eq(owner.getId()), any(), any(), any());
        }

        @Test
        @DisplayName("Renewal extends from the existing future expiry, not from now")
        void activate_renewalExtendsFromExistingExpiry() {
            UUID circleId = UUID.randomUUID();
            Circle paid = Circle.builder().id(circleId).name("Paid").isPublic(true)
                    .pricePerMonth(new BigDecimal("500")).createdBy(owner).build();
            LocalDateTime futureExpiry = LocalDateTime.now().plusDays(10);
            CircleMember member = CircleMember.builder()
                    .circle(paid).user(joiner)
                    .subscriptionStatus(SubscriptionStatus.ACTIVE)
                    .subscriptionExpiresAt(futureExpiry)
                    .build();
            when(circleMemberRepository.findByCircleIdAndUserId(circleId, joiner.getId()))
                    .thenReturn(Optional.of(member));
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            circleService.activateCircleSubscription(circleId, joiner.getId());

            // 10 remaining days + 30 new = ~40 days out
            assertTrue(member.getSubscriptionExpiresAt().isAfter(LocalDateTime.now().plusDays(39)));
        }

        @Test
        @DisplayName("Activating with no membership row throws")
        void activate_noMembership_throws() {
            UUID circleId = UUID.randomUUID();
            when(circleMemberRepository.findByCircleIdAndUserId(circleId, joiner.getId()))
                    .thenReturn(Optional.empty());

            assertThrows(IllegalArgumentException.class,
                    () -> circleService.activateCircleSubscription(circleId, joiner.getId()));
        }
    }

    // ─────────────────────────────────────────────
    //  COMMUNITY-INVITE GATING BY STATUS
    // ─────────────────────────────────────────────

    @Nested
    @DisplayName("Community invite gating")
    class InviteGating {

        private Circle paidCircleWithInvite(UUID circleId) {
            return Circle.builder().id(circleId).name("Paid").isPublic(true)
                    .pricePerMonth(new BigDecimal("500"))
                    .communityInviteUrl("https://chat.whatsapp.com/abc")
                    .createdBy(owner).build();
        }

        @Test
        @DisplayName("TRIAL member with an RSVP still does not get the invite link")
        void trialMember_inviteLocked() {
            UUID circleId = UUID.randomUUID();
            Circle circle = paidCircleWithInvite(circleId);
            CircleMember trial = CircleMember.builder()
                    .circle(circle).user(joiner)
                    .subscriptionStatus(SubscriptionStatus.TRIAL).build();
            when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
            when(circleMemberRepository.findByCircleId(circleId)).thenReturn(java.util.List.of(trial));
            when(circleMemberRepository.findByCircleIdAndUserId(circleId, joiner.getId()))
                    .thenReturn(Optional.of(trial));
            when(huddleParticipantRepository.existsByCircleIdAndUserId(circleId, joiner.getId()))
                    .thenReturn(true);

            CircleResponse resp = circleService.getCircleById(circleId, joiner);
            assertNull(resp.getCommunityInviteUrl());
            assertEquals("TRIAL", resp.getSubscriptionStatus());
        }

        @Test
        @DisplayName("ACTIVE member with an RSVP receives the invite link")
        void activeMember_inviteUnlocked() {
            UUID circleId = UUID.randomUUID();
            Circle circle = paidCircleWithInvite(circleId);
            CircleMember active = CircleMember.builder()
                    .circle(circle).user(joiner)
                    .subscriptionStatus(SubscriptionStatus.ACTIVE).build();
            when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
            when(circleMemberRepository.findByCircleId(circleId)).thenReturn(java.util.List.of(active));
            when(circleMemberRepository.findByCircleIdAndUserId(circleId, joiner.getId()))
                    .thenReturn(Optional.of(active));
            when(huddleParticipantRepository.existsByCircleIdAndUserId(circleId, joiner.getId()))
                    .thenReturn(true);

            CircleResponse resp = circleService.getCircleById(circleId, joiner);
            assertEquals("https://chat.whatsapp.com/abc", resp.getCommunityInviteUrl());
        }
    }
}
