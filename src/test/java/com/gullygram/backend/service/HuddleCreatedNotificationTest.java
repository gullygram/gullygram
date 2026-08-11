package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateHuddleRequest;
import com.gullygram.backend.dto.response.AuthorView;
import com.gullygram.backend.entity.*;
import com.gullygram.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("HUDDLE_CREATED notification — HuddleService")
class HuddleCreatedNotificationTest {

    @Mock private HuddleRepository huddleRepository;
    @Mock private HuddleParticipantRepository huddleParticipantRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuthorViewService authorViewService;
    @Mock private KarmaService karmaService;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private NotificationService notificationService;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private PushNotificationService pushNotificationService;

    @InjectMocks private HuddleService huddleService;

    private UUID creatorId;
    private UUID member1Id;
    private UUID member2Id;
    private UUID circleId;
    private User creator;
    private User member1;
    private User member2;
    private Circle circle;

    @BeforeEach
    void setUp() {
        creatorId = UUID.randomUUID();
        member1Id = UUID.randomUUID();
        member2Id = UUID.randomUUID();
        circleId  = UUID.randomUUID();

        creator = User.builder().id(creatorId).build();
        member1 = User.builder().id(member1Id).build();
        member2 = User.builder().id(member2Id).build();
        circle  = Circle.builder().id(circleId).name("Whitefield Runners").isPublic(true).build();
    }

    private CreateHuddleRequest baseRequest() {
        CreateHuddleRequest req = new CreateHuddleRequest();
        req.setTitle("Badminton March");
        req.setLat(12.97);
        req.setLon(77.75);
        req.setLocationName("Whitefield");
        req.setStartTime(LocalDateTime.now().plusHours(2));
        req.setEndTime(LocalDateTime.now().plusHours(4));
        req.setMaxParticipants(10);
        req.setGenderFilter(Huddle.GenderFilter.EVERYONE);
        return req;
    }

    private void stubCreatePath(UUID circleIdToUse) {
        when(userRepository.findById(creatorId)).thenReturn(Optional.of(creator));

        Map<UUID, Huddle> savedHuddles = new HashMap<>();
        when(huddleRepository.save(any(Huddle.class))).thenAnswer(inv -> {
            Huddle h = inv.getArgument(0);
            if (h.getId() == null) h.setId(UUID.randomUUID());
            savedHuddles.put(h.getId(), h);
            return h;
        });
        when(huddleRepository.findById(any())).thenAnswer(inv ->
                Optional.ofNullable(savedHuddles.get(inv.<UUID>getArgument(0))));

        when(userProfileRepository.findUsersNearLocation(anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(Collections.emptyList());
        when(huddleParticipantRepository.findByHuddleIdAndUserId(any(), eq(creatorId)))
                .thenReturn(Optional.empty());
        when(huddleParticipantRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(huddleParticipantRepository.countByHuddleIdAndStatus(any(), any())).thenReturn(0L);
        when(huddleParticipantRepository.existsByHuddleIdAndUserIdAndStatus(any(), any(), any()))
                .thenReturn(true);
        when(authorViewService.buildAuthorView(any(), any()))
                .thenReturn(AuthorView.builder().userId(creatorId).alias("ok_axis").build());

        if (circleIdToUse != null) {
            when(circleRepository.findById(circleIdToUse)).thenReturn(Optional.of(circle));
            // FIXED: Mock findByCircleIdAndUserId with OWNER role, not just existsByCircleIdAndUserId
            // The service checks for operator role (OWNER or ADMIN), not just membership
            CircleMember creatorMembership = CircleMember.builder()
                    .user(creator)
                    .circle(circle)
                    .role(CircleMember.CircleRole.OWNER)
                    .build();
            when(circleMemberRepository.findByCircleIdAndUserId(circleIdToUse, creatorId))
                    .thenReturn(Optional.of(creatorMembership));
            when(circleMemberRepository.existsByCircleIdAndUserId(circleIdToUse, creatorId))
                    .thenReturn(true);
        }
    }

    // ── Circle huddle notifications ────────────────────────────────────────────

    @Nested
    @DisplayName("Circle huddle — HUDDLE_CREATED notifications")
    class CircleHuddleNotifications {

        @Test
        @DisplayName("circle huddle created → HUDDLE_CREATED notification sent to each member (excluding creator)")
        void circleHuddle_notifiesMembersExcludingCreator() {
            stubCreatePath(circleId);

            CircleMember cm1 = CircleMember.builder().user(member1).build();
            CircleMember cm2 = CircleMember.builder().user(member2).build();
            CircleMember creatorMember = CircleMember.builder().user(creator).build();

            when(circleMemberRepository.findByCircleId(circleId))
                    .thenReturn(List.of(cm1, cm2, creatorMember));

            CreateHuddleRequest req = baseRequest();
            req.setCircleId(circleId);

            huddleService.createHuddle(creatorId, req);

            // HUDDLE_CREATED notification must be sent to member1 and member2, NOT creator
            ArgumentCaptor<UUID> userCaptor = ArgumentCaptor.forClass(UUID.class);
            ArgumentCaptor<Notification.NotificationType> typeCaptor =
                    ArgumentCaptor.forClass(Notification.NotificationType.class);

            verify(notificationService, times(2))
                    .createNotification(userCaptor.capture(), typeCaptor.capture(), any(), any(), any(), any());

            List<UUID> notifiedUsers = userCaptor.getAllValues();
            assertTrue(notifiedUsers.contains(member1Id), "member1 must be notified");
            assertTrue(notifiedUsers.contains(member2Id), "member2 must be notified");
            assertFalse(notifiedUsers.contains(creatorId), "creator must NOT be notified");

            assertTrue(typeCaptor.getAllValues().stream()
                    .allMatch(t -> t == Notification.NotificationType.HUDDLE_CREATED),
                    "all notification types must be HUDDLE_CREATED");
        }

        @Test
        @DisplayName("circle huddle created → FCM push sent to each member (excluding creator)")
        void circleHuddle_fcmPushSentToMembers() {
            stubCreatePath(circleId);

            CircleMember cm1 = CircleMember.builder().user(member1).build();
            CircleMember cm2 = CircleMember.builder().user(member2).build();

            when(circleMemberRepository.findByCircleId(circleId))
                    .thenReturn(List.of(cm1, cm2));

            CreateHuddleRequest req = baseRequest();
            req.setCircleId(circleId);

            huddleService.createHuddle(creatorId, req);

            // Push is sent during both HUDDLE_CREATED and joinHuddle flows — capture all and verify members are included
            ArgumentCaptor<UUID> pushCaptor = ArgumentCaptor.forClass(UUID.class);
            verify(pushNotificationService, atLeast(2))
                    .sendPushToUser(pushCaptor.capture(), any(), any(), any());

            List<UUID> allPushed = pushCaptor.getAllValues();
            assertTrue(allPushed.contains(member1Id), "member1 must receive FCM push");
            assertTrue(allPushed.contains(member2Id), "member2 must receive FCM push");
        }

        @Test
        @DisplayName("notification message contains huddle title and circle name")
        void notificationMessage_containsTitleAndCircleName() {
            stubCreatePath(circleId);

            CircleMember cm1 = CircleMember.builder().user(member1).build();
            when(circleMemberRepository.findByCircleId(circleId)).thenReturn(List.of(cm1));

            CreateHuddleRequest req = baseRequest();
            req.setCircleId(circleId);

            huddleService.createHuddle(creatorId, req);

            ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
            verify(notificationService).createNotification(any(), any(), any(), any(), any(), messageCaptor.capture());

            String msg = messageCaptor.getValue();
            assertTrue(msg.contains("Badminton March"), "message must contain huddle title");
            assertTrue(msg.contains("Whitefield Runners"), "message must contain circle name");
        }

        @Test
        @DisplayName("circle with no other members → zero notifications sent")
        void circleHuddle_noOtherMembers_zeroNotifications() {
            stubCreatePath(circleId);
            when(circleMemberRepository.findByCircleId(circleId)).thenReturn(Collections.emptyList());

            CreateHuddleRequest req = baseRequest();
            req.setCircleId(circleId);

            huddleService.createHuddle(creatorId, req);

            verify(notificationService, never()).createNotification(any(), any(), any(), any(), any(), any());
            verify(pushNotificationService, never()).sendPushToUser(any(), any(), any(), any());
        }
    }

    // ── Quick-start huddle — no circle notifications ────────────────────────

    @Nested
    @DisplayName("Quick-start huddle — no HUDDLE_CREATED circle notifications")
    class QuickStartNotifications {

        @Test
        @DisplayName("quick-start huddle → no HUDDLE_CREATED notifications sent")
        void quickStart_noCircleNotification() {
            stubCreatePath(null);

            huddleService.createHuddle(creatorId, baseRequest());

            // notificationService may still be called for nearby users (HUDDLE_NEARBY)
            // but never with HUDDLE_CREATED type
            verify(notificationService, never()).createNotification(
                    any(), eq(Notification.NotificationType.HUDDLE_CREATED),
                    any(), any(), any(), any());
        }
    }
}
