package com.gullygram.backend.service;

import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.GuardianInvite;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.GuardianInviteRepository;
import com.gullygram.backend.repository.StudentSkillProfileRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GuardianServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private GuardianInviteRepository guardianInviteRepository;
    @Mock private StudentSkillProfileRepository skillProfileRepository;

    @InjectMocks private GuardianService guardianService;

    private UUID circleId;
    private User coach, parent;
    private Circle circle;

    @BeforeEach
    void setUp() {
        circleId = UUID.randomUUID();
        coach = User.builder().id(UUID.randomUUID()).build();
        parent = User.builder().id(UUID.randomUUID()).build();
        circle = Circle.builder().id(circleId).name("Dolphins").pricePerMonth(java.math.BigDecimal.ZERO).build();
    }

    @Test
    void addManagedChild_asOperator_createsChildMemberAndInvite() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, coach.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.OWNER).build()));
        when(userProfileRepository.existsByAlias(anyString())).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(i -> { User u = i.getArgument(0); u.setId(UUID.randomUUID()); return u; });
        when(guardianInviteRepository.findByCode(anyString())).thenReturn(Optional.empty());
        when(guardianInviteRepository.save(any(GuardianInvite.class))).thenAnswer(i -> i.getArgument(0));

        var res = guardianService.addManagedChild(coach, circleId, "Aarav", "+91999");

        assertEquals("Aarav", res.realName());
        assertNotNull(res.code());
        assertNotNull(res.childId());
        ArgumentCaptor<CircleMember> cm = ArgumentCaptor.forClass(CircleMember.class);
        verify(circleMemberRepository).save(cm.capture());
        assertEquals(CircleMember.CircleRole.MEMBER, cm.getValue().getRole());
    }

    @Test
    void addManagedChild_asMember_isForbidden() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, coach.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.MEMBER).build()));
        assertThrows(ResponseStatusException.class,
                () -> guardianService.addManagedChild(coach, circleId, "Aarav", null));
    }

    @Test
    void linkChild_setsManagedBy_andMarksLinked() {
        User child = User.builder().id(UUID.randomUUID())
                .profile(UserProfile.builder().alias("kid1").realName("Aarav").build()).build();
        GuardianInvite invite = GuardianInvite.builder().childUser(child).code("ABC123")
                .status(GuardianInvite.Status.PENDING).build();
        when(guardianInviteRepository.findByCode("ABC123")).thenReturn(Optional.of(invite));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
        when(circleMemberRepository.findByUser(child)).thenReturn(List.of());

        var summary = guardianService.linkChild(parent, "ABC123");

        assertEquals(parent, child.getManagedBy());
        assertEquals(GuardianInvite.Status.LINKED, invite.getStatus());
        assertEquals("Aarav", summary.realName());
    }

    @Test
    void linkChild_alreadyLinked_isConflict() {
        GuardianInvite invite = GuardianInvite.builder()
                .childUser(User.builder().id(UUID.randomUUID()).build())
                .code("X").status(GuardianInvite.Status.LINKED).build();
        when(guardianInviteRepository.findByCode("X")).thenReturn(Optional.of(invite));
        assertThrows(ResponseStatusException.class, () -> guardianService.linkChild(parent, "X"));
    }

    @Test
    void getMyChildren_rollsUpBatches() {
        User child = User.builder().id(UUID.randomUUID()).streakCount(5)
                .profile(UserProfile.builder().alias("kid1").realName("Aarav").build()).build();
        when(userRepository.findByManagedById(parent.getId())).thenReturn(List.of(child));
        when(circleMemberRepository.findByUser(child)).thenReturn(List.of(
                CircleMember.builder().role(CircleMember.CircleRole.MEMBER).circle(circle)
                        .subscriptionStatus(CircleMember.SubscriptionStatus.FREE).build()));
        when(skillProfileRepository.findByCircleIdAndUserId(circleId, child.getId())).thenReturn(Optional.empty());

        var kids = guardianService.getMyChildren(parent);

        assertEquals(1, kids.size());
        assertEquals("Aarav", kids.get(0).realName());
        assertEquals(5, kids.get(0).streak());
        assertEquals(1, kids.get(0).batches().size());
        assertEquals("Dolphins", kids.get(0).batches().get(0).batchName());
    }
}
