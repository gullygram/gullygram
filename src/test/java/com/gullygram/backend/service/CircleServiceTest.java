package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateCircleRequest;
import com.gullygram.backend.dto.response.CircleResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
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
import java.util.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Comprehensive unit tests for CircleService covering:
 * - Circle creation with owner role assignment
 * - Multi-user join scenarios
 * - Public/private visibility toggling by host
 * - Edge cases: duplicate joins, non-existent circles, unauthorized access
 */
@ExtendWith(MockitoExtension.class)
public class CircleServiceTest {

    @Mock
    private CircleRepository circleRepository;

    @Mock
    private CircleMemberRepository circleMemberRepository;

    @Mock
    private MessageService messageService;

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
            // Arrange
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

            // Act
            CircleResponse response = circleService.createCircle(owner, request);

            // Assert
            assertNotNull(response);
            assertEquals("Whitefield Runners", response.getName());

            // Verify owner was added as OWNER role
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
            // Arrange
            CreateCircleRequest request = new CreateCircleRequest();
            request.setName("Koramangala Runners");
            request.setDescription("Already exists");
            request.setPublic(true);
            request.setLat(12.93);
            request.setLon(77.62);

            when(circleRepository.existsByName("Koramangala Runners")).thenReturn(true);

            // Act & Assert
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
            // Arrange
            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.empty());
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            // Act
            assertDoesNotThrow(() -> circleService.joinCircle(memberUser, publicCircleId));

            // Assert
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
            // Arrange: create 5 unique users
            List<User> users = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                users.add(User.builder().id(UUID.randomUUID()).build());
            }

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            // Act: each user joins
            for (User user : users) {
                when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, user.getId()))
                        .thenReturn(Optional.empty());
                assertDoesNotThrow(() -> circleService.joinCircle(user, publicCircleId));
            }

            // Assert: save was called exactly 5 times, once per user
            verify(circleMemberRepository, times(5)).save(any(CircleMember.class));

            // Verify each save had MEMBER role
            ArgumentCaptor<CircleMember> captor = ArgumentCaptor.forClass(CircleMember.class);
            verify(circleMemberRepository, times(5)).save(captor.capture());
            List<CircleMember> allSaved = captor.getAllValues();

            assertEquals(5, allSaved.size());
            allSaved.forEach(m -> {
                assertEquals(CircleMember.CircleRole.MEMBER, m.getRole());
                assertEquals(publicCircle, m.getCircle());
            });

            // Verify all user IDs are unique
            Set<UUID> uniqueUserIds = new HashSet<>();
            allSaved.forEach(m -> uniqueUserIds.add(m.getUser().getId()));
            assertEquals(5, uniqueUserIds.size(), "All 5 users should be distinct");
        }

        @Test
        @DisplayName("User cannot join a private circle directly")
        void joinCircle_privateCircle_rejected() {
            // Arrange
            when(circleRepository.findById(privateCircleId)).thenReturn(Optional.of(privateCircle));

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.joinCircle(memberUser, privateCircleId));

            assertTrue(ex.getMessage().contains("Cannot join a private circle"));
            verify(circleMemberRepository, never()).save(any());
        }

        @Test
        @DisplayName("User cannot join the same circle twice")
        void joinCircle_duplicateJoin_rejected() {
            // Arrange: user already a member
            CircleMember existing = CircleMember.builder()
                    .circle(publicCircle)
                    .user(memberUser)
                    .role(CircleMember.CircleRole.MEMBER)
                    .build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(existing));

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.joinCircle(memberUser, publicCircleId));

            assertTrue(ex.getMessage().contains("already a member"));
            verify(circleMemberRepository, never()).save(any());
        }

        @Test
        @DisplayName("Joining a non-existent circle should throw")
        void joinCircle_circleNotFound_throws() {
            // Arrange
            UUID fakeId = UUID.randomUUID();
            when(circleRepository.findById(fakeId)).thenReturn(Optional.empty());

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.joinCircle(memberUser, fakeId));

            assertTrue(ex.getMessage().contains("Circle not found"));
        }

        @Test
        @DisplayName("10 concurrent-like joins to same circle should each succeed independently")
        void joinCircle_tenUsers_stressTest() {
            // Arrange: create 10 users
            List<User> users = IntStream.range(0, 10)
                    .mapToObj(i -> User.builder().id(UUID.randomUUID()).build())
                    .toList();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.save(any(CircleMember.class))).thenAnswer(inv -> inv.getArgument(0));

            // Act
            for (User user : users) {
                when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, user.getId()))
                        .thenReturn(Optional.empty());
                circleService.joinCircle(user, publicCircleId);
            }

            // Assert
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
    //  TOGGLE VISIBILITY (Public ↔ Private)
    // ═══════════════════════════════════════════════════════════

    @Nested
    @DisplayName("Toggle Circle Visibility")
    class ToggleVisibilityTests {

        @Test
        @DisplayName("Owner toggles circle from public → private")
        void toggleVisibility_ownerTogglesPublicToPrivate() {
            // Arrange
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));

            assertTrue(publicCircle.isPublic(), "Circle should start as public");

            // Act
            CircleResponse response = circleService.toggleVisibility(owner, publicCircleId, false);

            // Assert
            assertFalse(publicCircle.isPublic(), "Circle should now be private");
            verify(circleRepository).save(publicCircle);
        }

        @Test
        @DisplayName("Owner toggles circle from private → public")
        void toggleVisibility_ownerTogglesPrivateToPublic() {
            // Arrange
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(privateCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(privateCircleId)).thenReturn(Optional.of(privateCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(privateCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));

            assertFalse(privateCircle.isPublic(), "Circle should start as private");

            // Act
            CircleResponse response = circleService.toggleVisibility(owner, privateCircleId, true);

            // Assert
            assertTrue(privateCircle.isPublic(), "Circle should now be public");
            verify(circleRepository).save(privateCircle);
        }

        @Test
        @DisplayName("Regular MEMBER cannot toggle visibility")
        void toggleVisibility_nonOwnerForbidden() {
            // Arrange
            CircleMember memberMembership = CircleMember.builder()
                    .circle(publicCircle).user(memberUser).role(CircleMember.CircleRole.MEMBER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, memberUser.getId()))
                    .thenReturn(Optional.of(memberMembership));

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.toggleVisibility(memberUser, publicCircleId, false));

            assertTrue(ex.getMessage().contains("Only the circle owner"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("ADMIN cannot toggle visibility (only OWNER can)")
        void toggleVisibility_adminForbidden() {
            // Arrange
            User adminUser = User.builder().id(UUID.randomUUID()).build();
            CircleMember adminMembership = CircleMember.builder()
                    .circle(publicCircle).user(adminUser).role(CircleMember.CircleRole.ADMIN).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, adminUser.getId()))
                    .thenReturn(Optional.of(adminMembership));

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.toggleVisibility(adminUser, publicCircleId, false));

            assertTrue(ex.getMessage().contains("Only the circle owner"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("Non-member cannot toggle visibility")
        void toggleVisibility_nonMemberForbidden() {
            // Arrange
            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, nonMember.getId()))
                    .thenReturn(Optional.empty());

            // Act & Assert
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.toggleVisibility(nonMember, publicCircleId, false));

            assertTrue(ex.getMessage().contains("not a member"));
            verify(circleRepository, never()).save(any());
        }

        @Test
        @DisplayName("Toggling to private doesn't remove existing members")
        void toggleVisibility_existingMembersUnaffected() {
            // Arrange: circle has owner + 3 members
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            User user2 = User.builder().id(UUID.randomUUID()).build();
            User user3 = User.builder().id(UUID.randomUUID()).build();
            User user4 = User.builder().id(UUID.randomUUID()).build();

            CircleMember m2 = CircleMember.builder().circle(publicCircle).user(user2).role(CircleMember.CircleRole.MEMBER).build();
            CircleMember m3 = CircleMember.builder().circle(publicCircle).user(user3).role(CircleMember.CircleRole.MEMBER).build();
            CircleMember m4 = CircleMember.builder().circle(publicCircle).user(user4).role(CircleMember.CircleRole.MEMBER).build();

            List<CircleMember> allMembers = List.of(ownerMembership, m2, m3, m4);

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));

            // Act: toggle to private
            circleService.toggleVisibility(owner, publicCircleId, false);

            // Assert: no member deletions occurred
            verify(circleMemberRepository, never()).delete(any());
            verify(circleMemberRepository, never()).deleteAll(any());
            verify(circleMemberRepository, never()).deleteById(any());

            // Circle should now be private
            assertFalse(publicCircle.isPublic());
        }

        @Test
        @DisplayName("Owner toggles back and forth multiple times")
        void toggleVisibility_multipleToggles() {
            // Arrange
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));

            // Act: toggle public → private → public → private
            assertTrue(publicCircle.isPublic());

            circleService.toggleVisibility(owner, publicCircleId, false);
            assertFalse(publicCircle.isPublic());

            circleService.toggleVisibility(owner, publicCircleId, true);
            assertTrue(publicCircle.isPublic());

            circleService.toggleVisibility(owner, publicCircleId, false);
            assertFalse(publicCircle.isPublic());

            circleService.toggleVisibility(owner, publicCircleId, true);
            assertTrue(publicCircle.isPublic());

            // Assert: save was called 4 times
            verify(circleRepository, times(4)).save(publicCircle);
        }

        @Test
        @DisplayName("After toggling to private, new user cannot join")
        void toggleVisibility_thenJoinRejected() {
            // Arrange: owner toggles to private
            CircleMember ownerMembership = CircleMember.builder()
                    .circle(publicCircle).user(owner).role(CircleMember.CircleRole.OWNER).build();

            when(circleRepository.findById(publicCircleId)).thenReturn(Optional.of(publicCircle));
            when(circleMemberRepository.findByCircleIdAndUserId(publicCircleId, owner.getId()))
                    .thenReturn(Optional.of(ownerMembership));
            when(circleRepository.save(any(Circle.class))).thenAnswer(inv -> inv.getArgument(0));

            // Toggle to private
            circleService.toggleVisibility(owner, publicCircleId, false);
            assertFalse(publicCircle.isPublic());

            // Act: new user tries to join
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> circleService.joinCircle(nonMember, publicCircleId));

            // Assert
            assertTrue(ex.getMessage().contains("Cannot join a private circle"));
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
}
