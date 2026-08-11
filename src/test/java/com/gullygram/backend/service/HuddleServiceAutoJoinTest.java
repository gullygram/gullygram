package com.gullygram.backend.service;

import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Auto-join behaviour for huddle RSVP: a non-member RSVPing to a FREE + public
 * circle's huddle is silently joined into the circle (the WhatsApp share-link
 * funnel). Paid or private circles must keep the hard 403.
 */
@ExtendWith(MockitoExtension.class)
class HuddleServiceAutoJoinTest {

    @Mock private HuddleRepository huddleRepository;
    @Mock private HuddleParticipantRepository huddleParticipantRepository;
    @Mock private UserRepository userRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private CircleService circleService;

    @InjectMocks private HuddleService huddleService;

    private User outsider;
    private UUID outsiderId;
    private UUID circleId;
    private UUID huddleId;

    @BeforeEach
    void setUp() {
        outsiderId = UUID.randomUUID();
        circleId = UUID.randomUUID();
        huddleId = UUID.randomUUID();
        outsider = User.builder().id(outsiderId).build();
    }

    private Huddle huddleInCircle(Circle circle) {
        return Huddle.builder()
                .id(huddleId)
                .creator(User.builder().id(UUID.randomUUID()).build())
                .circle(circle)
                .status(Huddle.HuddleStatus.OPEN)
                .maxParticipants(10)
                .build();
    }

    @Test
    @DisplayName("Non-member RSVPing a free+public circle huddle is auto-joined into the circle")
    void joinHuddle_autoJoinsFreePublicCircle_forNonMember() {
        Circle freePublic = Circle.builder()
                .id(circleId).name("Whitefield Runners")
                .isPublic(true).pricePerMonth(BigDecimal.ZERO).build();
        Huddle huddle = huddleInCircle(freePublic);

        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(circleMemberRepository.existsByCircleIdAndUserId(circleId, outsiderId)).thenReturn(false);
        when(userRepository.findById(outsiderId)).thenReturn(Optional.of(outsider));
        when(huddleParticipantRepository.countByHuddleIdAndStatus(huddleId, HuddleParticipant.ParticipantStatus.JOINED))
                .thenReturn(0L);
        when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, outsiderId))
                .thenReturn(Optional.empty());

        assertDoesNotThrow(() -> huddleService.joinHuddle(huddleId, outsiderId));

        verify(circleService).joinCircle(any(User.class), eq(circleId));
        verify(huddleParticipantRepository, atLeastOnce()).save(any(HuddleParticipant.class));
    }

    @Test
    @DisplayName("Paid circle huddle still throws 403 for a non-member — auto-join must not bypass payment")
    void joinHuddle_stillThrows403_forPaidCircle() {
        Circle paid = Circle.builder()
                .id(circleId).name("Premium Cricket")
                .isPublic(true).pricePerMonth(new BigDecimal("199")).build();
        Huddle huddle = huddleInCircle(paid);

        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(circleMemberRepository.existsByCircleIdAndUserId(circleId, outsiderId)).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> huddleService.joinHuddle(huddleId, outsiderId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(circleService, never()).joinCircle(any(), any());
        verify(huddleParticipantRepository, never()).save(any(HuddleParticipant.class));
    }

    @Test
    @DisplayName("Private circle huddle still throws 403 for a non-member")
    void joinHuddle_stillThrows403_forPrivateCircle() {
        Circle privateCircle = Circle.builder()
                .id(circleId).name("Invite-only Trekkers")
                .isPublic(false).pricePerMonth(BigDecimal.ZERO).build();
        Huddle huddle = huddleInCircle(privateCircle);

        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(circleMemberRepository.existsByCircleIdAndUserId(circleId, outsiderId)).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> huddleService.joinHuddle(huddleId, outsiderId));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(circleService, never()).joinCircle(any(), any());
        verify(huddleParticipantRepository, never()).save(any(HuddleParticipant.class));
    }
}
