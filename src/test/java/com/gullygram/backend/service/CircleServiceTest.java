package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateCircleRequest;
import com.gullygram.backend.dto.response.CircleResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for CircleService covering:
 * - Circle creation with owner role assignment
 * - Join circle: success, private rejection (403), duplicate rejection (409), not-found
 * - Get circle by ID with enriched isMember / userRole fields
 * - Visibility toggle (owner only, member/admin forbidden, multi-toggle)
 */
@ExtendWith(MockitoExtension.class)
public class CircleServiceTest {

    @Mock
    private CircleRepository circleRepository;

    @Mock
    private CircleMemberRepository circleMemberRepository;

    @Mock
    private MessageService messageService;

    @Mock
    private com.gullygram.backend.repository.CircleBroadcastRepository circleBroadcastRepository;

    @Mock
    private com.gullygram.backend.repository.CircleMomentRepository circleMomentRepository;

    @Mock
    private com.gullygram.backend.service.PushNotificationService pushNotificationService;

    @Mock
    private HuddleParticipantRepository huddleParticipantRepository;

    @InjectMocks
    private CircleService circleService;

    private User owner;
    private User memberUser;
    private User nonMember;
    private Circle publicCircle;
    private Circle privateCircle;
    private UUID publicCircleId;
    private UUID privateCircleId;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(UUID.randomUUID()).build();
        memberUser = User.builder().id(UUID.randomUUID()).build();
        nonMember = User.builder().id(UUID.randomUUID()).build();

        publicCircleId = UUID.randomUUID();
        privateCircleId = UUID.randomUUID();

        publicCircle = Circle.builder()
                .id(publicCircleId)
                .name("Koramangala Runners")
                .description("Morning run crew")
                .isPublic(true)
                .pricePerMonth(BigDecimal.ZERO)
                .lat(12.93)
                .lon(77.62)
                .createdBy(owner)
                .build();

        privateCircle = Circle.builder()
                .id(privateCircleId)
                .name("VIP Fitness Circle")
                .description("Invite-only premium")
                .isPublic(false)
                .pricePerMonth(new BigDecimal("299"))
                .lat(12.97)
                .lon(77.75)
                .createdBy(owner)
                .build();
    }

    // ═══════════════════════════════════════════════════════════
    //  CREATE CIRCLE
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Create Circle")
    class CreateCircleTests {

        @Test
        @DisplayName("Creator should be auto-assigned OWNER role")
        void createCircle_ownerGetsOwnerRole() {
            CreateCircleRequest request = new CreateCircleRequest();
            request.setName("Whitefield Runners");
            request.setDescription("Morning jog group");
            request.setPublic(true);
            request.setLat(12.97);
            request.setLon(77.75);

            when(circleRepository.existsByName("Whitefield Runners")).thenReturn(false);
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> {
                Circle c = inv.getArgument(0);
                c.setId(UUID.randomUUID());
                return c;
            });
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            CircleResponse response = circleService.createCircle(owner, request);

            assertNotNull(response);
            assertEquals("Whitefield Runners", response.getName());

            ArgumentCaptor<CircleMember> memberCaptor = ArgumentCaptor.forClass(CircleMember.class);
            verify(circleMemberRepository).save(memberCaptor.capture());
            CircleMember savedMember = memberCaptor.getValue();

            assertEquals(CircleMember.CircleRole.OWNER, savedMember.getRole());
            assertEquals(owner.getId(), savedMember.getUser().getId());
            assertEquals(CircleMember.SubscriptionStatus.ACTIVE, savedMember.getSubscriptionStatus());
        }

        @Test
        @DisplayName("Duplicate circle name should throw exception")
        void createCircle_duplicateNameThrows() {
            CreateCircleRequest request = new CreateCircleRequest();
            request.setName("Koramangala Runners");
            request.setDescription("Already exists");
            request.setPublic(true);
            request.setLat(12.93);
            request.setLon(77.62);

            when(circleRepository.existsByName("Koramangala Runners")).thenReturn(true);

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.createCircle(owner, request));

            assertTrue(ex.getMessage().contains("already exists"));
            verify(circleRepository, never()).save(any());
            verify(circleMemberRepository, never()).save(any());
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  JOIN CIRCLE
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Join Circle")
    class JoinCircleTests {

        @Test
        @DisplayName("User should join a public circle successfully")
        void joinCircle_publicCircle_success() {
            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.empty());
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            assertDoesNotThrow(() -> circleService.joinCircle(memberUser, publicCircleId));

            ArgumentCaptor<CircleMember> captor = ArgumentCaptor.forClass(CircleMember.class);
            verify(circleMemberRepository).save(captor.capture());
            CircleMember saved = captor.getValue();

            assertEquals(CircleMember.CircleRole.MEMBER, saved.getRole());
            assertEquals(memberUser.getId(), saved.getUser().getId());
            assertEquals(CircleMember.SubscriptionStatus.FREE, saved.getSubscriptionStatus());
        }

        @Test
        @DisplayName("5 different users should all join the same public circle independently")
        void joinCircle_multipleUsers_allJoin() {
            List<User> users = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                users.add(User.builder().id(UUID.randomUUID()).build());
            }

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            for (User user : users) {
                when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, user.getId()))
                        .thenReturn(Optional.empty());
                assertDoesNotThrow(() -> circleService.joinCircle(user, publicCircleId));
            }

            ArgumentCaptor<CircleMember> captor = ArgumentCaptor.forClass(CircleMember.class);
            verify(circleMemberRepository, times(5)).save(captor.capture());
            List<CircleMember> allSaved = captor.getAllValues();

            assertEquals(5, allSaved.size());
            allSaved.forEach(m -> {
                assertEquals(CircleMember.CircleRole.MEMBER, m.getRole());
                assertEquals(publicCircle, m.getCircle());
            });

            Set<UUID> uniqueUserIds = new HashSet<>();
            allSaved.forEach(m -> uniqueUserIds.add(m.getUser().getId()));
            assertEquals(5, uniqueUserIds.size(), "All 5 users should be distinct");
        }

        @Test
        @DisplayName("Joining a private circle returns 403 FORBIDDEN")
        void joinCircle_privateCircle_returns403() {
            when(circleRepository.findById(privateCircleId)).thenReturn(Optional.of(privateCircle));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> circleService.joinCircle(memberUser, privateCircleId));

            assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
            assertTrue(ex.getReason().contains("Cannot join a private circle"));
            verify(circleMemberRepository, never()).save(any());
        }

        @Test
        @DisplayName("Duplicate join returns 409 CONFLICT")
        void joinCircle_duplicateJoin_returns409() {
            CircleMember existing = CircleMember.builder()
                    .circle(publicCircle)
                    .user(memberUser)
                    .role(CircleMember.CircleRole.MEMBER)
                    .build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(existing));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> circleService.joinCircle(memberUser, publicCircleId));

            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
            assertTrue(ex.getReason().contains("already a member"));
            verify(circleMemberRepository, never()).save(any());
        }

        @Test
        @DisplayName("Joining a non-existent circle throws IllegalArgumentException")
        void joinCircle_circleNotFound_throws() {
            UUID fakeId = UUID.randomUUID();
            when(circleRepository.findById(fakeId)).thenReturn(Optional.empty());

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.joinCircle(memberUser, fakeId));

            assertTrue(ex.getMessage().contains("Circle not found"));
        }

        @Test
        @DisplayName("403 FORBIDDEN — not 500 — when joining a private circle")
        void joinCircle_privateCircle_notA500() {
            when(circleRepository.findById(privateCircleId)).thenReturn(Optional.of(privateCircle));

            // Must be ResponseStatusException (carries HTTP status), NOT IllegalArgumentException (causes 500)
            assertThrows(ResponseStatusException.class,
                    () -> circleService.joinCircle(memberUser, privateCircleId));
            assertDoesNotThrow(() -> {
                try {
                    circleService.joinCircle(memberUser, privateCircleId);
                } catch (ResponseStatusException e) {
                    // expected
                } catch (IllegalArgumentException e) {
                    fail("IllegalArgumentException would produce a 500 — should use ResponseStatusException");
                }
            });
        }

        @Test
        @DisplayName("409 CONFLICT — not 500 — when already a member")
        void joinCircle_duplicate_notA500() {
            CircleMember existing = CircleMember.builder()
                    .circle(publicCircle).user(memberUser).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(existing));

            assertThrows(ResponseStatusException.class,
                    () -> circleService.joinCircle(memberUser, publicCircleId));
            assertDoesNotThrow(() -> {
                try {
                    circleService.joinCircle(memberUser, publicCircleId);
                } catch (ResponseStatusException e) {
                    // expected
                } catch (IllegalArgumentException e) {
                    fail("IllegalArgumentException would produce a 500 — should use ResponseStatusException");
                }
            });
        }

        @Test
        @DisplayName("10 concurrent-like joins to same circle should each succeed independently")
        void joinCircle_tenUsers_stressTest() {
            List<User> users = IntStream.range(0, 10)
                    .mapToObj(i -> User.builder().id(UUID.randomUUID()).build())
                    .toList();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            for (User user : users) {
                when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, user.getId()))
                        .thenReturn(Optional.empty());
                circleService.joinCircle(user, publicCircleId);
            }

            ArgumentCaptor<CircleMember> captor = ArgumentCaptor.forClass(CircleMember.class);
            verify(circleMemberRepository, times(10)).save(captor.capture());

            Set<UUID> userIds = new HashSet<>();
            captor.getAllValues().forEach(m -> {
                assertEquals(CircleMember.CircleRole.MEMBER, m.getRole());
                userIds.add(m.getUser().getId());
            });
            assertEquals(10, userIds.size(), "All 10 users should be distinct");
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  GET CIRCLE BY ID (enriched isMember / userRole fields)
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Get Circle By ID — enriched fields")
    class GetCircleByIdTests {

        @Test
        @DisplayName("isMember=true and correct role when user is already a MEMBER")
        void getCircleById_userIsMember_returnsTrueAndRole() {
            CircleMember membership = CircleMember.builder()
                    .circle(publicCircle).user(memberUser).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of(membership));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(membership));

            CircleResponse response = circleService.getCircleById(publicCircleId, memberUser);

            assertTrue(response.getIsMember(), "isMember should be true for an existing member");
            assertEquals("MEMBER", response.getUserRole());
            assertEquals(1, response.getMemberCount());
        }

        @Test
        @DisplayName("isMember=false and null role when user is not a member")
        void getCircleById_userNotMember_returnsFalseAndNullRole() {
            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of());
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, nonMember.getId()))
                    .thenReturn(Optional.empty());

            CircleResponse response = circleService.getCircleById(publicCircleId, nonMember);

            assertFalse(response.getIsMember(), "isMember should be false for a non-member");
            assertNull(response.getUserRole(), "userRole should be null for a non-member");
            assertEquals(0, response.getMemberCount());
        }

        @Test
        @DisplayName("OWNER role is returned correctly")
        void getCircleById_ownerRole_returned() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of(ownerMembership));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));

            CircleResponse response = circleService.getCircleById(publicCircleId, owner);

            assertTrue(response.getIsMember());
            assertEquals("OWNER", response.getUserRole());
        }

        @Test
        @DisplayName("ADMIN role is returned correctly")
        void getCircleById_adminRole_returned() {
            User adminUser = User.builder().id(UUID.randomUUID()).build();
            CircleMember adminMembership = CircleMember.builder()
                    .circle(publicCircle).user(adminUser).role(CircleMember.CircleRole.ADMIN).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of(adminMembership));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, adminUser.getId()))
                    .thenReturn(Optional.of(adminMembership));

            CircleResponse response = circleService.getCircleById(publicCircleId, adminUser);

            assertTrue(response.getIsMember());
            assertEquals("ADMIN", response.getUserRole());
        }

        @Test
        @DisplayName("memberCount reflects the actual number of members")
        void getCircleById_memberCountIsAccurate() {
            List<CircleMember> fiveMembers = IntStream.range(0, 5)
                    .mapToObj(i -> CircleMember.builder()
                            .circle(publicCircle)
                            .user(User.builder().id(UUID.randomUUID()).build())
                            .role(CircleMember.CircleRole.MEMBER)
                            .build())
                    .toList();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(fiveMembers);
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, nonMember.getId()))
                    .thenReturn(Optional.empty());

            CircleResponse response = circleService.getCircleById(publicCircleId, nonMember);

            assertEquals(5, response.getMemberCount());
        }

        @Test
        @DisplayName("After joining, isMember flips from false → true")
        void getCircleById_afterJoin_isMemberBecomesTrue() {
            // Before join: not a member
            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of());
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.empty());

            CircleResponse before = circleService.getCircleById(publicCircleId, memberUser);
            assertFalse(before.getIsMember(), "Should not be a member before joining");

            // Simulate join
            CircleMember newMembership = CircleMember.builder()
                    .circle(publicCircle).user(memberUser).role(CircleMember.CircleRole.MEMBER).build();
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of(newMembership));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(newMembership));

            CircleResponse after = circleService.getCircleById(publicCircleId, memberUser);
            assertTrue(after.getIsMember(), "Should be a member after joining");
            assertEquals("MEMBER", after.getUserRole());
        }

        @Test
        @DisplayName("Circle not found throws IllegalArgumentException")
        void getCircleById_notFound_throws() {
            UUID fakeId = UUID.randomUUID();
            when(circleRepository.findById(fakeId)).thenReturn(Optional.empty());

            assertThrows(IllegalArgumentException.class,
                    () -> circleService.getCircleById(fakeId, nonMember));
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  TOGGLE VISIBILITY (Public ↔ Private)
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Toggle Circle Visibility")
    class ToggleVisibilityTests {

        @Test
        @DisplayName("Owner toggles circle from public → private")
        void toggleVisibility_ownerTogglesPublicToPrivate() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));

            assertTrue(publicCircle.isPublic());

            circleService.toggleVisibility(owner, publicCircleId, false);

            assertFalse(publicCircle.isPublic());
            verify(circleRepository).save(publicCircle);
        }

        @Test
        @DisplayName("Owner toggles circle from private → public")
        void toggleVisibility_ownerTogglesPrivateToPublic() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(privateCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(privateCircleId)).thenReturn(Optional.of(privateCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(privateCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));

            assertFalse(privateCircle.isPublic());

            circleService.toggleVisibility(owner, privateCircleId, true);

            assertTrue(privateCircle.isPublic());
            verify(circleRepository).save(privateCircle);
        }

        @Test
        @DisplayName("Regular MEMBER cannot toggle visibility")
        void toggleVisibility_nonOwnerForbidden() {
            CircleMember memberMembership = CircleMember.builder()
                    .circle(publicCircle).user(memberUser).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(memberMembership));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.toggleVisibility(memberUser, publicCircleId, false));

            assertTrue(ex.getMessage().contains("Only the circle owner"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("ADMIN cannot toggle visibility (only OWNER can)")
        void toggleVisibility_adminForbidden() {
            User adminUser = User.builder().id(UUID.randomUUID()).build();
            CircleMember adminMembership = CircleMember.builder()
                    .circle(publicCircle).user(adminUser).role(CircleMember.CircleRole.ADMIN).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, adminUser.getId()))
                    .thenReturn(Optional.of(adminMembership));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.toggleVisibility(adminUser, publicCircleId, false));

            assertTrue(ex.getMessage().contains("Only the circle owner"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("Non-member cannot toggle visibility")
        void toggleVisibility_nonMemberForbidden() {
            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, nonMember.getId()))
                    .thenReturn(Optional.empty());

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.toggleVisibility(nonMember, publicCircleId, false));

            assertTrue(ex.getMessage().contains("not a member"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("Toggling to private doesn't remove existing members")
        void toggleVisibility_existingMembersUnaffected() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));

            circleService.toggleVisibility(owner, publicCircleId, false);

            verify(circleMemberRepository, never()).delete(any());
            verify(circleMemberRepository, never()).deleteAll(any());
            verify(circleMemberRepository, never()).deleteById(any());
            assertFalse(publicCircle.isPublic());
        }

        @Test
        @DisplayName("Owner toggles back and forth multiple times")
        void toggleVisibility_multipleToggles() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));

            assertTrue(publicCircle.isPublic());

            circleService.toggleVisibility(owner, publicCircleId, false);
            assertFalse(publicCircle.isPublic());

            circleService.toggleVisibility(owner, publicCircleId, true);
            assertTrue(publicCircle.isPublic());

            circleService.toggleVisibility(owner, publicCircleId, false);
            assertFalse(publicCircle.isPublic());

            circleService.toggleVisibility(owner, publicCircleId, true);
            assertTrue(publicCircle.isPublic());

            verify(circleRepository, times(4)).save(publicCircle);
        }

        @Test
        @DisplayName("After toggling to private, new user gets 403 FORBIDDEN (not 500)")
        void toggleVisibility_thenJoinRejected_returns403() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));

            circleService.toggleVisibility(owner, publicCircleId, false);
            assertFalse(publicCircle.isPublic());

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> circleService.joinCircle(nonMember, publicCircleId));

            assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
            verify(circleMemberRepository, never()).save(any(CircleMember.class));
        }

        @Test
        @DisplayName("Toggle circle not found throws exception")
        void toggleVisibility_circleNotFound() {
            UUID fakeId = UUID.randomUUID();
            when(circleRepository.findById(fakeId)).thenReturn(Optional.empty());

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.toggleVisibility(owner, fakeId, false));

            assertTrue(ex.getMessage().contains("Circle not found"));
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  A1 — OWNER promotes/demotes ADMIN role
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Member role updates — A1 promote/demote")
    class UpdateMemberRoleTests {

        private User regular;

        @org.junit.jupiter.api.BeforeEach
        void seed() {
            regular = User.builder().id(UUID.randomUUID()).build();
        }

        @Test
        @DisplayName("OWNER promotes MEMBER → ADMIN")
        void ownerPromotesMember() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();
            CircleMember targetMembership = CircleMember.builder()
                    .circle(publicCircle).user(regular).role(CircleMember.CircleRole.MEMBER)
                    .joinedAt(java.time.LocalDateTime.now()).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, regular.getId()))
                    .thenReturn(Optional.of(targetMembership));
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            var resp = circleService.updateMemberRole(owner, publicCircleId, regular.getId(), "ADMIN");

            assertEquals("ADMIN", resp.getRole());
            assertEquals(CircleMember.CircleRole.ADMIN, targetMembership.getRole());
        }

        @Test
        @DisplayName("ADMIN cannot change another member's role → 403")
        void adminCannotChangeRoles() {
            User adminUser = User.builder().id(UUID.randomUUID()).build();
            CircleMember adminMembership = CircleMember.builder()
                    .circle(publicCircle).user(adminUser).role(CircleMember.CircleRole.ADMIN).build();
            CircleMember targetMembership = CircleMember.builder()
                    .circle(publicCircle).user(regular).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, adminUser.getId()))
                    .thenReturn(Optional.of(adminMembership));
            lenient().when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, regular.getId()))
                    .thenReturn(Optional.of(targetMembership));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> circleService.updateMemberRole(adminUser, publicCircleId, regular.getId(), "ADMIN"));

            assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
            verify(circleMemberRepository, never()).save(any());
        }

        @Test
        @DisplayName("OWNER cannot reassign the OWNER role through this endpoint")
        void cannotChangeOwnerRole() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> circleService.updateMemberRole(owner, publicCircleId, owner.getId(), "MEMBER"));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        }

        @Test
        @DisplayName("Garbage role string → 400")
        void invalidRoleRejected() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();
            CircleMember targetMembership = CircleMember.builder()
                    .circle(publicCircle).user(regular).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, regular.getId()))
                    .thenReturn(Optional.of(targetMembership));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> circleService.updateMemberRole(owner, publicCircleId, regular.getId(), "SUPERHERO"));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  B1 — communityInviteUrl gated behind first RSVP
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Community invite URL — B1 install-gate")
    class CommunityInviteUrlTests {

        @BeforeEach
        void stubCircle() {
            publicCircle.setCommunityInviteUrl("https://chat.whatsapp.com/abc123");
        }

        @Test
        @DisplayName("URL visible after user has RSVP'd to a huddle in this circle")
        void inviteUrl_shownAfterFirstRsvp() {
            CircleMember membership = CircleMember.builder()
                    .circle(publicCircle).user(memberUser).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of(membership));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(membership));
            when(huddleParticipantRepository.existsByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(true);

            CircleResponse response = circleService.getCircleById(publicCircleId, memberUser);

            assertEquals("https://chat.whatsapp.com/abc123", response.getCommunityInviteUrl());
        }

        @Test
        @DisplayName("URL hidden before user has RSVP'd to any huddle")
        void inviteUrl_hiddenBeforeFirstRsvp() {
            CircleMember membership = CircleMember.builder()
                    .circle(publicCircle).user(memberUser).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of(membership));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(membership));
            when(huddleParticipantRepository.existsByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(false);

            CircleResponse response = circleService.getCircleById(publicCircleId, memberUser);

            assertNull(response.getCommunityInviteUrl(), "URL must be null until user has RSVP'd");
        }

        @Test
        @DisplayName("OWNER/ADMIN can set the community invite URL")
        void setCommunityInviteUrl_ownerCanSet() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of(ownerMembership));
            when(huddleParticipantRepository.existsByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(true);

            circleService.setCommunityInviteUrl(owner, publicCircleId, "https://chat.whatsapp.com/newlink");

            ArgumentCaptor<Circle> captor = ArgumentCaptor.forClass(Circle.class);
            verify(circleRepository).save(captor.capture());
            assertEquals("https://chat.whatsapp.com/newlink", captor.getValue().getCommunityInviteUrl());
        }

        @Test
        @DisplayName("Regular MEMBER cannot set the community invite URL → 403")
        void setCommunityInviteUrl_memberForbidden() {
            CircleMember membership = CircleMember.builder()
                    .circle(publicCircle).user(memberUser).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(membership));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> circleService.setCommunityInviteUrl(memberUser, publicCircleId, "https://chat.whatsapp.com/x"));

            assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
            verify(circleRepository, never()).save(any());
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  CIRCLE MOMENTS — photo upload (feature verification)
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Circle Moments — member-only photo upload")
    class CircleMomentsTests {

        @Test
        @DisplayName("Member uploads moment → persisted with correct uploader, circle, imageUrl")
        void addMoment_member_persistsCorrectly() {
            CircleMember membership = CircleMember.builder()
                    .circle(publicCircle).user(memberUser).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(membership));
            when(circleMomentRepository.save(any(com.gullygram.backend.entity.CircleMoment.class)))
                    .thenAnswer(inv -> {
                        var m = (com.gullygram.backend.entity.CircleMoment) inv.getArgument(0);
                        m.setId(UUID.randomUUID());
                        return m;
                    });

            var response = circleService.addMoment(memberUser, publicCircleId,
                    "https://cdn.example.com/grid.jpg", "Sunset run");

            assertNotNull(response, "Response must be returned");
            assertEquals("https://cdn.example.com/grid.jpg", response.getImageUrl());
            assertEquals("Sunset run", response.getCaption());
            assertEquals(memberUser.getId(), response.getUploaderId());

            ArgumentCaptor<com.gullygram.backend.entity.CircleMoment> captor =
                    ArgumentCaptor.forClass(com.gullygram.backend.entity.CircleMoment.class);
            verify(circleMomentRepository).save(captor.capture());
            var saved = captor.getValue();
            assertEquals(publicCircle, saved.getCircle());
            assertEquals(memberUser, saved.getUploader());
        }

        @Test
        @DisplayName("Non-member uploading moment → 403 FORBIDDEN, nothing persisted")
        void addMoment_nonMember_returns403() {
            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, nonMember.getId()))
                    .thenReturn(Optional.empty());

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> circleService.addMoment(nonMember, publicCircleId,
                            "https://cdn.example.com/grid.jpg", "Hijacked!"));

            assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
            assertTrue(ex.getReason().contains("must be a member"));
            verify(circleMomentRepository, never()).save(any());
        }

        @Test
        @DisplayName("Upload to non-existent circle → 404 NOT_FOUND")
        void addMoment_circleNotFound_returns404() {
            UUID fakeId = UUID.randomUUID();
            when(circleRepository.findById(fakeId)).thenReturn(Optional.empty());

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> circleService.addMoment(memberUser, fakeId,
                            "https://cdn.example.com/grid.jpg", null));

            assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
            verify(circleMomentRepository, never()).save(any());
        }

        @Test
        @DisplayName("getMoments returns moments DESC by createdAt")
        void getMoments_returnsAllForCircle() {
            var moment1 = com.gullygram.backend.entity.CircleMoment.builder()
                    .id(UUID.randomUUID()).circle(publicCircle).uploader(memberUser)
                    .imageUrl("https://cdn.example.com/1.jpg").caption("first").build();
            var moment2 = com.gullygram.backend.entity.CircleMoment.builder()
                    .id(UUID.randomUUID()).circle(publicCircle).uploader(owner)
                    .imageUrl("https://cdn.example.com/2.jpg").caption("second").build();

            when(circleMomentRepository.findByCircleIdOrderByCreatedAtDesc(publicCircleId))
                    .thenReturn(List.of(moment2, moment1));

            var moments = circleService.getMoments(publicCircleId);

            assertEquals(2, moments.size());
            assertEquals("https://cdn.example.com/2.jpg", moments.get(0).getImageUrl(),
                    "Newest moment first (DESC)");
            assertEquals("https://cdn.example.com/1.jpg", moments.get(1).getImageUrl());
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  UPDATE CIRCLE PRICE (Owner-only pricing control)
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Update Circle Price")
    class UpdatePriceTests {

        @Test
        @DisplayName("Owner sets price from ₹0 → ₹199")
        void updatePrice_ownerSetsPrice_success() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of(ownerMembership));

            CircleResponse response = circleService.updatePrice(owner, publicCircleId, new BigDecimal("199"));

            assertEquals(new BigDecimal("199"), response.getPricePerMonth());
            verify(circleRepository).save(publicCircle);
            assertEquals(new BigDecimal("199"), publicCircle.getPricePerMonth());
        }

        @Test
        @DisplayName("Owner sets price to ₹0 (free circle)")
        void updatePrice_ownerSetsFree_success() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(privateCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(privateCircleId)).thenReturn(Optional.of(privateCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(privateCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));
            when(circleMemberRepository.findByCircleId(privateCircleId)).thenReturn(List.of(ownerMembership));

            CircleResponse response = circleService.updatePrice(owner, privateCircleId, BigDecimal.ZERO);

            assertEquals(BigDecimal.ZERO, response.getPricePerMonth());
        }

        @Test
        @DisplayName("Regular MEMBER cannot change price")
        void updatePrice_memberForbidden() {
            CircleMember memberMembership = CircleMember.builder()
                    .circle(publicCircle).user(memberUser).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(memberMembership));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.updatePrice(memberUser, publicCircleId, new BigDecimal("99")));

            assertTrue(ex.getMessage().contains("Only the circle owner"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("ADMIN cannot change price (only OWNER can)")
        void updatePrice_adminForbidden() {
            User adminUser = User.builder().id(UUID.randomUUID()).build();
            CircleMember adminMembership = CircleMember.builder()
                    .circle(publicCircle).user(adminUser).role(CircleMember.CircleRole.ADMIN).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, adminUser.getId()))
                    .thenReturn(Optional.of(adminMembership));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.updatePrice(adminUser, publicCircleId, new BigDecimal("99")));

            assertTrue(ex.getMessage().contains("Only the circle owner"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("Non-member cannot change price")
        void updatePrice_nonMemberForbidden() {
            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, nonMember.getId()))
                    .thenReturn(Optional.empty());

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.updatePrice(nonMember, publicCircleId, new BigDecimal("99")));

            assertTrue(ex.getMessage().contains("not a member"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("Negative price is rejected")
        void updatePrice_negativePrice_rejected() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.updatePrice(owner, publicCircleId, new BigDecimal("-50")));

            assertTrue(ex.getMessage().contains("cannot be negative"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("Circle not found throws IllegalArgumentException")
        void updatePrice_circleNotFound() {
            UUID fakeId = UUID.randomUUID();
            when(circleRepository.findById(fakeId)).thenReturn(Optional.empty());

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.updatePrice(owner, fakeId, new BigDecimal("99")));

            assertTrue(ex.getMessage().contains("Circle not found"));
        }

        @Test
        @DisplayName("Owner updates price multiple times — latest value persists")
        void updatePrice_multipleUpdates() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of(ownerMembership));

            circleService.updatePrice(owner, publicCircleId, new BigDecimal("99"));
            assertEquals(new BigDecimal("99"), publicCircle.getPricePerMonth());

            circleService.updatePrice(owner, publicCircleId, new BigDecimal("199"));
            assertEquals(new BigDecimal("199"), publicCircle.getPricePerMonth());

            circleService.updatePrice(owner, publicCircleId, BigDecimal.ZERO);
            assertEquals(BigDecimal.ZERO, publicCircle.getPricePerMonth());

            verify(circleRepository, times(3)).save(publicCircle);
        }

        @Test
        @DisplayName("pricePerMonth is returned in CircleResponse after update")
        void updatePrice_reflectedInResponse() {
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));
            when(circleMemberRepository.findByCircleId(publicCircleId)).thenReturn(List.of(ownerMembership));

            CircleResponse response = circleService.updatePrice(owner, publicCircleId, new BigDecimal("499.50"));

            assertNotNull(response.getPricePerMonth());
            assertEquals(new BigDecimal("499.50"), response.getPricePerMonth());
            assertEquals("OWNER", response.getUserRole());
            assertTrue(response.getIsMember());
        }
    }
}
