package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateChallengeRequest;
import com.gullygram.backend.dto.response.ChallengeResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleChallenge;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.CircleChallengeRepository;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChallengeServiceTest {

    @Mock private CircleChallengeRepository challengeRepository;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private HuddleParticipantRepository huddleParticipantRepository;
    @Mock private CircleService circleService;

    @InjectMocks private ChallengeService challengeService;

    private UUID circleId;
    private User owner;
    private Circle circle;

    @BeforeEach
    void setUp() {
        circleId = UUID.randomUUID();
        owner = User.builder().id(UUID.randomUUID()).build();
        circle = Circle.builder().id(circleId).name("Whitefield Runners").build();
    }

    private CreateChallengeRequest req() {
        CreateChallengeRequest r = new CreateChallengeRequest();
        r.setTitle("October Mileage");
        r.setMetric(CircleChallenge.Metric.DISTANCE);
        r.setGoalValue(new BigDecimal("100"));
        r.setStartDate(LocalDate.now());
        r.setEndDate(LocalDate.now().plusDays(20));
        r.setReward("Top 3 → medal");
        return r;
    }

    private User runner(String alias, String real) {
        return User.builder().id(UUID.randomUUID())
                .profile(UserProfile.builder().alias(alias).realName(real).build())
                .build();
    }

    @Test
    void create_asMember_isForbidden() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, owner.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.MEMBER).build()));
        assertThrows(ResponseStatusException.class,
                () -> challengeService.createChallenge(owner, circleId, req()));
        verify(challengeRepository, never()).save(any());
    }

    @Test
    void create_asOwner_savesAndBroadcasts() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, owner.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.OWNER).build()));
        when(challengeRepository.save(any(CircleChallenge.class))).thenAnswer(i -> i.getArgument(0));
        when(huddleParticipantRepository.findByCircleAndHuddleEndedBetween(eq(circleId), any(), any()))
                .thenReturn(List.of());

        ChallengeResponse res = challengeService.createChallenge(owner, circleId, req());

        assertEquals("October Mileage", res.getTitle());
        assertEquals("ACTIVE", res.getStatus());
        verify(circleService).broadcastToMembers(eq(owner), eq(circleId), any());
    }

    @Test
    void create_endBeforeStart_isBadRequest() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, owner.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(CircleMember.CircleRole.ADMIN).build()));
        CreateChallengeRequest r = req();
        r.setStartDate(LocalDate.now());
        r.setEndDate(LocalDate.now().minusDays(1));
        assertThrows(ResponseStatusException.class,
                () -> challengeService.createChallenge(owner, circleId, r));
    }

    @Test
    void getActive_ranksByDistance_flagsTop3_andComputesMyProgress() {
        User me = owner;
        me.setProfile(UserProfile.builder().alias("me").realName("Me").build());
        User a = runner("a", "Aaron");
        User b = runner("b", "Bina");
        User c = runner("c", "Chetan");

        CircleChallenge ch = CircleChallenge.builder()
                .id(UUID.randomUUID()).circle(circle).title("Oct")
                .metric(CircleChallenge.Metric.DISTANCE)
                .goalValue(new BigDecimal("100")).collectiveGoal(new BigDecimal("200"))
                .startDate(LocalDate.now().minusDays(5)).endDate(LocalDate.now().plusDays(5))
                .status(CircleChallenge.Status.ACTIVE).createdBy(owner).build();
        when(challengeRepository.findFirstByCircleIdAndStatusOrderByStartDateDesc(
                circleId, CircleChallenge.Status.ACTIVE)).thenReturn(Optional.of(ch));

        // Aaron 60, Bina 40, Chetan 30, me 50  → ranks: Aaron, me, Bina, Chetan
        when(huddleParticipantRepository.findByCircleAndHuddleEndedBetween(eq(circleId), any(), any()))
                .thenReturn(List.of(
                        HuddleParticipant.builder().user(a).runDistanceKm(new BigDecimal("60")).build(),
                        HuddleParticipant.builder().user(b).runDistanceKm(new BigDecimal("40")).build(),
                        HuddleParticipant.builder().user(c).runDistanceKm(new BigDecimal("30")).build(),
                        HuddleParticipant.builder().user(me).runDistanceKm(new BigDecimal("50")).build(),
                        // a second logged run for me → totals to 50? keep single to keep math clear
                        HuddleParticipant.builder().user(b).runDistanceKm(null).build() // null skipped
                ));

        ChallengeResponse res = challengeService.getActiveChallenge(circleId, me);

        assertEquals(4, res.getStandings().size());
        assertEquals("Aaron", res.getStandings().get(0).getRealName());
        assertEquals(0, new BigDecimal("60").compareTo(res.getStandings().get(0).getValue()));
        assertTrue(res.getStandings().get(0).isWinner());
        assertTrue(res.getStandings().get(2).isWinner());   // rank 3
        assertFalse(res.getStandings().get(3).isWinner());  // rank 4 not a winner
        // me = 50 → rank 2, pct 50, club total 180 → clubPct 90
        assertEquals(2, res.getMyRank());
        assertEquals(50, res.getMyPct());
        assertEquals(0, new BigDecimal("180").compareTo(res.getClubTotal()));
        assertEquals(90, res.getClubPct());
    }

    @Test
    void getActive_noChallenge_returnsNull() {
        when(challengeRepository.findFirstByCircleIdAndStatusOrderByStartDateDesc(
                circleId, CircleChallenge.Status.ACTIVE)).thenReturn(Optional.empty());
        assertNull(challengeService.getActiveChallenge(circleId, owner));
    }
}
