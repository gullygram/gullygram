package com.gullygram.backend.service;

import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CircleServiceBroadcastTest {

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

    @InjectMocks
    private CircleService circleService;

    private User owner;
    private User admin;
    private User member;
    private User nonMember;
    private Circle circle;
    private UUID circleId;

    @BeforeEach
    void setUp() {
        circleId = UUID.randomUUID();
        owner = User.builder().id(UUID.randomUUID()).build();
        admin = User.builder().id(UUID.randomUUID()).build();
        member = User.builder().id(UUID.randomUUID()).build();
        nonMember = User.builder().id(UUID.randomUUID()).build();
        circle = Circle.builder().id(circleId).createdBy(owner).build();
    }

    @Test
    void broadcastToMembers_ownerSucceeds() {
        // Arrange
        CircleMember ownerMembership = CircleMember.builder()
                .circle(circle).user(owner).role(CircleMember.CircleRole.OWNER).build();
        CircleMember memberMembership = CircleMember.builder()
                .circle(circle).user(member).role(CircleMember.CircleRole.MEMBER).build();
        List<CircleMember> allMembers = Arrays.asList(ownerMembership, memberMembership);

        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, owner.getId())).thenReturn(Optional.of(ownerMembership));
        when(circleMemberRepository.findByCircleId(circleId)).thenReturn(allMembers);

        // Act
        int result = circleService.broadcastToMembers(owner, circleId, "Hello");

        // Assert
        assertEquals(1, result);
        verify(messageService, times(1)).sendMessageImplicit(owner.getId(), member.getId(), "Hello");
    }

    @Test
    void broadcastToMembers_adminSucceeds() {
        // Arrange
        CircleMember adminMembership = CircleMember.builder()
                .circle(circle).user(admin).role(CircleMember.CircleRole.ADMIN).build();
        CircleMember memberMembership = CircleMember.builder()
                .circle(circle).user(member).role(CircleMember.CircleRole.MEMBER).build();
        List<CircleMember> allMembers = Arrays.asList(adminMembership, memberMembership);

        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, admin.getId())).thenReturn(Optional.of(adminMembership));
        when(circleMemberRepository.findByCircleId(circleId)).thenReturn(allMembers);

        // Act
        int result = circleService.broadcastToMembers(admin, circleId, "Hello Admin");

        // Assert
        assertEquals(1, result);
        verify(messageService, times(1)).sendMessageImplicit(admin.getId(), member.getId(), "Hello Admin");
    }

    @Test
    void broadcastToMembers_memberForbidden() {
        // Arrange
        CircleMember memberMembership = CircleMember.builder()
                .circle(circle).user(member).role(CircleMember.CircleRole.MEMBER).build();

        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, member.getId())).thenReturn(Optional.of(memberMembership));

        // Act & Assert
        assertThrows(ResponseStatusException.class, () -> circleService.broadcastToMembers(member, circleId, "Hello"));
    }

    @Test
    void broadcastToMembers_nonMemberForbidden() {
        // Arrange
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, nonMember.getId())).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ResponseStatusException.class, () -> circleService.broadcastToMembers(nonMember, circleId, "Hello"));
    }

    @Test
    void broadcastToMembers_circleNotFound() {
        // Arrange
        when(circleRepository.findById(circleId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(ResponseStatusException.class, () -> circleService.broadcastToMembers(owner, circleId, "Hello"));
    }
}
