package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateHuddleRequest;
import com.gullygram.backend.dto.response.AuthorView;
import com.gullygram.backend.dto.response.HuddleResponse;
import com.gullygram.backend.entity.*;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Feature verification tests for HuddleService covering:
 *
 *   1. photoUrl persistence on createHuddle (huddle photo in detail page)
 *   2. Non-member 403 rejection when joining a circle's huddle
 *   3. Circle event badge — circleId/circleName populated in response
 *   4. Quick-start vs Circle-event — circleId is null vs set
 */
@ExtendWith(MockitoExtension.class)
class HuddleServiceFeatureTest {

    @Mock private HuddleRepository huddleRepository;
    @Mock private HuddleParticipantRepository huddleParticipantRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuthorViewService authorViewService;
    @Mock private KarmaService karmaService;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private NotificationService notificationService;
    @Mock private UserProfileRepository userProfileRepository;

    @InjectMocks private HuddleService huddleService;

    private User creator;
    private User outsider;
    private UUID creatorId;
    private UUID outsiderId;
    private Circle circle;
    private UUID circleId;

    @BeforeEach
    void setUp() {
        creatorId  = UUID.randomUUID();
        outsiderId = UUID.randomUUID();
        circleId   = UUID.randomUUID();

        creator  = User.builder().id(creatorId).build();
        outsider = User.builder().id(outsiderId).build();
        circle   = Circle.builder().id(circleId).name("Koramangala Runners").isPublic(true).build();
    }

    /** Build a valid CreateHuddleRequest with sensible defaults */
    private CreateHuddleRequest baseRequest() {
        CreateHuddleRequest req = new CreateHuddleRequest();
        req.setTitle("Saturday Run");
        req.setDescription("Easy 5k");
        req.setLat(12.93);
        req.setLon(77.62);
        req.setLocationName("Cubbon Park");
        req.setStartTime(LocalDateTime.now().plusHours(1));
        req.setEndTime(LocalDateTime.now().plusHours(3));
        req.setMaxParticipants(8);
        req.setGenderFilter(Huddle.GenderFilter.EVERYONE);
        return req;
    }

    /** Stub the boilerplate dependencies needed by createHuddle → joinHuddle → convertToResponse */
    private void stubCommonCreatePath() {
        when(userRepository.findById(creatorId)).thenReturn(Optional.of(creator));

        // Link save & findById through a shared map so the internal joinHuddle call can locate the just-saved huddle
        Map<UUID, Huddle> savedHuddles = new HashMap<>();
        when(huddleRepository.save(any(Huddle.class))).thenAnswer(inv -> {
            Huddle h = inv.getArgument(0);
            if (h.getId() == null) h.setId(UUID.randomUUID());
            savedHuddles.put(h.getId(), h);
            return h;
        });
        when(huddleRepository.findById(any(UUID.class))).thenAnswer(inv ->
                Optional.ofNullable(savedHuddles.get(inv.<UUID>getArgument(0)))
        );

        // No nearby users → no notifications fired
        when(userProfileRepository.findUsersNearLocation(anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(Collections.emptyList());
        // Auto-join path
        when(huddleParticipantRepository.findByHuddleIdAndUserId(any(), eq(creatorId)))
                .thenReturn(Optional.empty());
        when(huddleParticipantRepository.save(any(HuddleParticipant.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(huddleParticipantRepository.countByHuddleIdAndStatus(any(), any())).thenReturn(0L);
        when(huddleParticipantRepository.existsByHuddleIdAndUserIdAndStatus(any(), any(), any()))
                .thenReturn(true);
        // AuthorView for response building
        when(authorViewService.buildAuthorView(any(), any()))
                .thenReturn(AuthorView.builder().userId(creatorId).alias("creator").build());
    }

    // ─── 1. PHOTO URL PERSISTENCE ─────────────────────────────────────────────

    @Nested
    @DisplayName("1. photoUrl — persisted on create and returned in response")
    class PhotoUrlPersistence {

        @Test
        @DisplayName("Quick-start huddle persists photoUrl and returns it in the response")
        void createHuddle_persistsPhotoUrl() {
            stubCommonCreatePath();

            CreateHuddleRequest req = baseRequest();
            req.setPhotoUrl("https://example.com/test.jpg");

            HuddleResponse res = huddleService.createHuddle(creatorId, req);

            // Captured entity has the photoUrl set
            ArgumentCaptor<Huddle> captor = ArgumentCaptor.forClass(Huddle.class);
            verify(huddleRepository).save(captor.capture());
            assertEquals("https://example.com/test.jpg", captor.getValue().getPhotoUrl());

            // Response includes the photoUrl
            assertEquals("https://example.com/test.jpg", res.getPhotoUrl());
        }

        @Test
        @DisplayName("Huddle without photoUrl → response photoUrl is null (not blank string)")
        void createHuddle_nullPhotoUrl_returnsNull() {
            stubCommonCreatePath();

            HuddleResponse res = huddleService.createHuddle(creatorId, baseRequest());

            assertNull(res.getPhotoUrl(), "photoUrl should be null when not provided");
        }
    }

    // ─── 2. NON-MEMBER 403 ON CIRCLE HUDDLE JOIN ──────────────────────────────

    @Nested
    @DisplayName("2. Non-member 403 — joining a circle huddle as outsider")
    class NonMemberCircleJoin {

        @Test
        @DisplayName("Non-member joining a PAID/private circle's huddle → 403 FORBIDDEN with explanatory message")
        void joinCircleHuddle_NonMember_ShouldReturn403() {
            UUID huddleId = UUID.randomUUID();
            // Private circle: auto-join must NOT apply — non-member stays hard-gated.
            Circle privateCircle = Circle.builder()
                    .id(circleId).name("Invite-only Trekkers").isPublic(false).build();
            Huddle huddle = Huddle.builder()
                    .id(huddleId)
                    .creator(creator)
                    .circle(privateCircle)
                    .status(Huddle.HuddleStatus.OPEN)
                    .maxParticipants(10)
                    .build();

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            // Outsider is not a member of the circle
            when(circleMemberRepository.existsByCircleIdAndUserId(circleId, outsiderId)).thenReturn(false);

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> huddleService.joinHuddle(huddleId, outsiderId));

            assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
            assertTrue(ex.getReason().contains("must be a member of the circle"),
                    "Error message should explain the circle membership requirement");
            // No participant record created
            verify(huddleParticipantRepository, never()).save(any(HuddleParticipant.class));
        }

        @Test
        @DisplayName("Member of the circle CAN join the circle's huddle")
        void joinCircleHuddle_Member_ShouldSucceed() {
            UUID huddleId = UUID.randomUUID();
            Huddle huddle = Huddle.builder()
                    .id(huddleId)
                    .creator(creator)
                    .circle(circle)
                    .status(Huddle.HuddleStatus.OPEN)
                    .maxParticipants(10)
                    .build();

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            // outsider IS a circle member in this scenario
            when(circleMemberRepository.existsByCircleIdAndUserId(circleId, outsiderId)).thenReturn(true);
            when(huddleParticipantRepository.countByHuddleIdAndStatus(huddleId, HuddleParticipant.ParticipantStatus.JOINED))
                    .thenReturn(0L);
            when(userRepository.findById(outsiderId)).thenReturn(Optional.of(outsider));
            when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, outsiderId))
                    .thenReturn(Optional.empty());

            assertDoesNotThrow(() -> huddleService.joinHuddle(huddleId, outsiderId));
            verify(huddleParticipantRepository, atLeastOnce()).save(any(HuddleParticipant.class));
        }

        @Test
        @DisplayName("Quick-start huddle (no circle) — anyone can join, no membership check")
        void joinQuickStartHuddle_AnyoneCanJoin() {
            UUID huddleId = UUID.randomUUID();
            Huddle huddle = Huddle.builder()
                    .id(huddleId)
                    .creator(creator)
                    .circle(null) // ← quick-start: no circle linkage
                    .status(Huddle.HuddleStatus.OPEN)
                    .maxParticipants(10)
                    .build();

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleParticipantRepository.countByHuddleIdAndStatus(huddleId, HuddleParticipant.ParticipantStatus.JOINED))
                    .thenReturn(0L);
            when(userRepository.findById(outsiderId)).thenReturn(Optional.of(outsider));
            when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, outsiderId))
                    .thenReturn(Optional.empty());

            assertDoesNotThrow(() -> huddleService.joinHuddle(huddleId, outsiderId));
            // Membership check should NOT have been called for a non-circle huddle
            verify(circleMemberRepository, never()).existsByCircleIdAndUserId(any(), any());
        }
    }

    // ─── 3. CIRCLE EVENT BADGE — circleId / circleName in response ────────────

    @Nested
    @DisplayName("3. Circle event badge — circleId/circleName populated for circle huddles")
    class CircleEventBadge {

        @Test
        @DisplayName("testCircleHuddleResponse_ContainsCircleFields")
        void circleHuddleResponse_containsCircleFields() {
            stubCommonCreatePath();
            when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
            // FIXED: Mock findByCircleIdAndUserId with OWNER role, not just membership
            // Service checks for operator role (OWNER or ADMIN) when creating circle huddles
            CircleMember creatorMembership = CircleMember.builder()
                    .user(creator)
                    .circle(circle)
                    .role(CircleMember.CircleRole.OWNER)
                    .build();
            when(circleMemberRepository.findByCircleIdAndUserId(circleId, creatorId))
                    .thenReturn(Optional.of(creatorMembership));
            when(circleMemberRepository.existsByCircleIdAndUserId(circleId, creatorId)).thenReturn(true);

            CreateHuddleRequest req = baseRequest();
            req.setCircleId(circleId);
            req.setPhotoUrl("https://example.com/test.jpg");

            HuddleResponse res = huddleService.createHuddle(creatorId, req);

            assertEquals(circleId, res.getCircleId(),
                    "circleId must surface in the response so frontend can render the 🔵 badge");
            assertEquals("Koramangala Runners", res.getCircleName(),
                    "circleName must surface so the badge can show the circle name");
            assertEquals("https://example.com/test.jpg", res.getPhotoUrl());
        }
    }

    // ─── 4. QUICK-START VS CIRCLE-EVENT ───────────────────────────────────────

    @Nested
    @DisplayName("4. Quick-start vs Circle-event — circleId discriminator")
    class QuickStartVsCircleEvent {

        @Test
        @DisplayName("testQuickStartHuddle_CircleFieldsAreNull")
        void quickStartHuddle_circleFieldsAreNull() {
            stubCommonCreatePath();

            CreateHuddleRequest req = baseRequest();
            // No circleId set — quick-start path
            assertNull(req.getCircleId());

            HuddleResponse res = huddleService.createHuddle(creatorId, req);

            assertNull(res.getCircleId(),   "Quick-start huddle must have null circleId");
            assertNull(res.getCircleName(), "Quick-start huddle must have null circleName");

            // Circle repo was NEVER queried — confirms quick-start short-circuits cleanly
            verify(circleRepository, never()).findById(any());
        }

        @Test
        @DisplayName("Circle-event huddle has BOTH circleId and circleName non-null")
        void circleEventHuddle_circleFieldsAreSet() {
            stubCommonCreatePath();
            when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
            // FIXED: Mock findByCircleIdAndUserId with OWNER role for authorization check
            CircleMember creatorMembership = CircleMember.builder()
                    .user(creator)
                    .circle(circle)
                    .role(CircleMember.CircleRole.OWNER)
                    .build();
            when(circleMemberRepository.findByCircleIdAndUserId(circleId, creatorId))
                    .thenReturn(Optional.of(creatorMembership));
            when(circleMemberRepository.existsByCircleIdAndUserId(circleId, creatorId)).thenReturn(true);

            CreateHuddleRequest req = baseRequest();
            req.setCircleId(circleId);

            HuddleResponse res = huddleService.createHuddle(creatorId, req);

            assertNotNull(res.getCircleId());
            assertNotNull(res.getCircleName());
            verify(circleRepository).findById(circleId);
        }

        @Test
        @DisplayName("Circle-event with non-existent circleId → 404 NOT_FOUND")
        void circleEventHuddle_invalidCircleId_returns404() {
            when(userRepository.findById(creatorId)).thenReturn(Optional.of(creator));
            UUID fakeCircleId = UUID.randomUUID();
            when(circleRepository.findById(fakeCircleId)).thenReturn(Optional.empty());

            CreateHuddleRequest req = baseRequest();
            req.setCircleId(fakeCircleId);

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> huddleService.createHuddle(creatorId, req));
            assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
            verify(huddleRepository, never()).save(any());
        }
    }
}
