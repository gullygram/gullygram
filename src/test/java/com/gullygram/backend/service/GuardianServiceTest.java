package com.gullygram.backend.service;

import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.GuardianInvite;
import com.gullygram.backend.entity.StudentSkill;
import com.gullygram.backend.entity.StudentSkillProfile;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.GuardianInviteRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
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
    @Mock private HuddleParticipantRepository huddleParticipantRepository;
    @Mock private com.gullygram.backend.repository.HuddleRepository huddleRepository;
    @Mock private ManagedAccountService managedAccountService;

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

        // FIXED: Mock ManagedAccountService which was missing
        User childUser = User.builder().id(UUID.randomUUID()).build();
        GuardianInvite mockInvite = GuardianInvite.builder().childUser(childUser).code("INVITE123").build();
        when(managedAccountService.createManagedAccount("Aarav", null)).thenReturn(childUser);
        when(managedAccountService.createInvite(childUser, "+91999", coach)).thenReturn(mockInvite);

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

    @Test
    void enrollExistingChild_reusesProfileInAnotherBatch() {
        UUID targetId = UUID.randomUUID();
        Circle target = Circle.builder().id(targetId).name("Skating").pricePerMonth(java.math.BigDecimal.ZERO).build();
        // a credential-less managed kid currently in `circle` (which the coach operates)
        User child = User.builder().id(UUID.randomUUID())
                .profile(UserProfile.builder().alias("kid1").realName("Aarav").build()).build();

        when(circleRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(circleMemberRepository.findByCircleIdAndUserId(targetId, coach.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.OWNER).build()));
        when(userRepository.findById(child.getId())).thenReturn(Optional.of(child));
        // coached-children resolution: coach owns `circle` + `target`, child is a MEMBER of `circle`
        when(circleMemberRepository.findByUser(coach)).thenReturn(List.of(
                CircleMember.builder().role(CircleMember.CircleRole.OWNER).circle(circle).build(),
                CircleMember.builder().role(CircleMember.CircleRole.OWNER).circle(target).build()));
        when(circleMemberRepository.findByCircleId(circleId)).thenReturn(List.of(
                CircleMember.builder().role(CircleMember.CircleRole.MEMBER).user(child).build()));
        when(circleMemberRepository.findByCircleId(targetId)).thenReturn(List.of());
        when(circleMemberRepository.findByCircleIdAndUserId(targetId, child.getId())).thenReturn(Optional.empty());
        when(circleMemberRepository.findByUser(child)).thenReturn(List.of());

        guardianService.enrollExistingChild(coach, targetId, child.getId());

        ArgumentCaptor<CircleMember> cm = ArgumentCaptor.forClass(CircleMember.class);
        verify(circleMemberRepository).save(cm.capture());
        assertEquals(CircleMember.CircleRole.MEMBER, cm.getValue().getRole());
        assertEquals(child, cm.getValue().getUser());
    }

    @Test
    void enrollExistingChild_alreadyInBatch_isConflict() {
        User child = User.builder().id(UUID.randomUUID()).build();
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, coach.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.OWNER).build()));
        when(userRepository.findById(child.getId())).thenReturn(Optional.of(child));
        when(circleMemberRepository.findByUser(coach)).thenReturn(List.of(
                CircleMember.builder().role(CircleMember.CircleRole.OWNER).circle(circle).build()));
        when(circleMemberRepository.findByCircleId(circleId)).thenReturn(List.of(
                CircleMember.builder().role(CircleMember.CircleRole.MEMBER).user(child).build()));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, child.getId()))
                .thenReturn(Optional.of(CircleMember.builder().build()));

        assertThrows(ResponseStatusException.class,
                () -> guardianService.enrollExistingChild(coach, circleId, child.getId()));
        verify(circleMemberRepository, never()).save(any());
    }

    @Test
    void getChildDetail_notMyChild_isForbidden() {
        User someoneElse = User.builder().id(UUID.randomUUID()).build();
        User child = User.builder().id(UUID.randomUUID()).managedBy(someoneElse).build();
        when(userRepository.findById(child.getId())).thenReturn(Optional.of(child));
        assertThrows(ResponseStatusException.class, () -> guardianService.getChildDetail(parent, child.getId()));
    }

    @Test
    void getChildDetail_rollsUpStageSkillsAndAttendance() {
        User child = User.builder().id(UUID.randomUUID()).managedBy(parent).streakCount(2)
                .profile(UserProfile.builder().alias("kid1").realName("Aditya").build()).build();
        when(userRepository.findById(child.getId())).thenReturn(Optional.of(child));
        when(huddleParticipantRepository.findByUser(child)).thenReturn(List.of());
        when(circleMemberRepository.findByUser(child)).thenReturn(List.of(
                CircleMember.builder().role(CircleMember.CircleRole.MEMBER).circle(circle).build()));
        StudentSkillProfile profile = StudentSkillProfile.builder()
                .currentStage("Yellow Belt")
                .skills(List.of(StudentSkill.builder().skillName("Kata").level(2).progressPct(60).build()))
                .build();
        when(skillProfileRepository.findByCircleIdAndUserId(circleId, child.getId())).thenReturn(Optional.of(profile));

        var detail = guardianService.getChildDetail(parent, child.getId());

        assertEquals("Aditya", detail.realName());
        assertEquals(2, detail.streak());
        assertEquals(1, detail.batches().size());
        assertEquals("Yellow Belt", detail.batches().get(0).stage());
        assertEquals(1, detail.batches().get(0).skills().size());
        assertEquals("Kata", detail.batches().get(0).skills().get(0).skillName());
        assertEquals(0, detail.batches().get(0).attendedSessions());
    }
}
