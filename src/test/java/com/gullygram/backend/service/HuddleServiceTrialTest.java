package com.gullygram.backend.service;

import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.CircleMember.SubscriptionStatus;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
 * Unit tests for trial-session burn-down on QR check-in.
 * A TRIAL member of a paid circle uses one trial session per attended huddle;
 * exhausting the allowance drops them to TRIAL_EXPIRED with a pay nudge.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Trial-session tracking on check-in")
class HuddleServiceTrialTest {

    @Mock private HuddleRepository huddleRepository;
    @Mock private HuddleParticipantRepository huddleParticipantRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuthorViewService authorViewService;
    @Mock private KarmaService karmaService;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private NotificationService notificationService;
    @Mock private com.gullygram.backend.repository.UserProfileRepository userProfileRepository;
    @Mock private PushNotificationService pushNotificationService;
    @Mock private StreakService streakService;
    @Mock private CircleService circleService;

    @InjectMocks private HuddleService huddleService;

    private UUID huddleId;
    private UUID memberId;
    private User member;
    private Huddle huddle;
    private HuddleParticipant participant;
    private final String token = "validtoken123";

    private Huddle baseHuddle(Circle circle) {
        Huddle h = Huddle.builder()
                .id(huddleId)
                .creator(User.builder().id(UUID.randomUUID()).build())
                .title("Build Session")
                .status(Huddle.HuddleStatus.OPEN)
                .startTime(LocalDateTime.now().plusMinutes(30))
                .endTime(LocalDateTime.now().plusHours(2))
                .maxParticipants(10)
                .circle(circle)
                .build();
        h.setQrToken(token);
        h.setQrExpiresAt(LocalDateTime.now().plusMinutes(10));
        return h;
    }

    @BeforeEach
    void setUp() {
        huddleId = UUID.randomUUID();
        memberId = UUID.randomUUID();
        member = User.builder().id(memberId).build();
    }

    private void wireCheckIn() {
        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, memberId))
                .thenReturn(Optional.of(participant));
        when(huddleParticipantRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId)).thenReturn(1L);
    }

    private CircleMember trialMember(Circle circle, int used) {
        return CircleMember.builder()
                .circle(circle).user(member)
                .subscriptionStatus(SubscriptionStatus.TRIAL)
                .trialSessionsUsed(used)
                .build();
    }

    @Test
    @DisplayName("Trial member with sessions remaining stays TRIAL, counter increments")
    void trialMember_sessionsRemaining_staysTrial() {
        Circle circle = Circle.builder().id(UUID.randomUUID()).name("Paid")
                .pricePerMonth(new BigDecimal("500")).trialSessionsAllowed(2)
                .createdBy(member).build();
        huddle = baseHuddle(circle);
        participant = HuddleParticipant.builder().id(UUID.randomUUID()).huddle(huddle).user(member)
                .status(HuddleParticipant.ParticipantStatus.JOINED).checkedIn(false).build();
        CircleMember cm = trialMember(circle, 0);

        wireCheckIn();
        when(circleMemberRepository.findByCircleIdAndUserId(circle.getId(), memberId))
                .thenReturn(Optional.of(cm));

        huddleService.checkIn(huddleId, memberId, token);

        assertEquals(1, cm.getTrialSessionsUsed());
        assertEquals(SubscriptionStatus.TRIAL, cm.getSubscriptionStatus());
        verify(pushNotificationService, never())
                .sendPushToUser(eq(memberId), any(), any(), any());
    }

    @Test
    @DisplayName("Trial member on last allowed session drops to TRIAL_EXPIRED with pay nudge")
    void trialMember_lastSession_dropsToExpired() {
        Circle circle = Circle.builder().id(UUID.randomUUID()).name("Paid")
                .pricePerMonth(new BigDecimal("500")).trialSessionsAllowed(1)
                .createdBy(member).build();
        huddle = baseHuddle(circle);
        participant = HuddleParticipant.builder().id(UUID.randomUUID()).huddle(huddle).user(member)
                .status(HuddleParticipant.ParticipantStatus.JOINED).checkedIn(false).build();
        CircleMember cm = trialMember(circle, 0);

        wireCheckIn();
        when(circleMemberRepository.findByCircleIdAndUserId(circle.getId(), memberId))
                .thenReturn(Optional.of(cm));

        huddleService.checkIn(huddleId, memberId, token);

        assertEquals(1, cm.getTrialSessionsUsed());
        assertEquals(SubscriptionStatus.TRIAL_EXPIRED, cm.getSubscriptionStatus());
        verify(pushNotificationService).sendPushToUser(eq(memberId), any(), any(), any());
    }

    @Test
    @DisplayName("ACTIVE member check-in does not touch trial state")
    void activeMember_noTrialChange() {
        Circle circle = Circle.builder().id(UUID.randomUUID()).name("Paid")
                .pricePerMonth(new BigDecimal("500")).trialSessionsAllowed(1)
                .createdBy(member).build();
        huddle = baseHuddle(circle);
        participant = HuddleParticipant.builder().id(UUID.randomUUID()).huddle(huddle).user(member)
                .status(HuddleParticipant.ParticipantStatus.JOINED).checkedIn(false).build();
        CircleMember cm = CircleMember.builder().circle(circle).user(member)
                .subscriptionStatus(SubscriptionStatus.ACTIVE).trialSessionsUsed(0).build();

        wireCheckIn();
        when(circleMemberRepository.findByCircleIdAndUserId(circle.getId(), memberId))
                .thenReturn(Optional.of(cm));

        huddleService.checkIn(huddleId, memberId, token);

        assertEquals(0, cm.getTrialSessionsUsed());
        assertEquals(SubscriptionStatus.ACTIVE, cm.getSubscriptionStatus());
    }

    @Test
    @DisplayName("Free-circle huddle check-in does no trial tracking")
    void freeCircle_noTrialTracking() {
        Circle free = Circle.builder().id(UUID.randomUUID()).name("Free")
                .pricePerMonth(BigDecimal.ZERO).createdBy(member).build();
        huddle = baseHuddle(free);
        participant = HuddleParticipant.builder().id(UUID.randomUUID()).huddle(huddle).user(member)
                .status(HuddleParticipant.ParticipantStatus.JOINED).checkedIn(false).build();

        wireCheckIn();

        huddleService.checkIn(huddleId, memberId, token);

        verify(circleMemberRepository, never()).findByCircleIdAndUserId(any(), any());
    }
}
