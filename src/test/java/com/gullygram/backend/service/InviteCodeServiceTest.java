package com.gullygram.backend.service;

import com.gullygram.backend.entity.*;
import com.gullygram.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InviteCodeServiceTest {

    @Mock private InviteCodeRepository inviteCodeRepository;
    @Mock private InviteCreditLedgerRepository ledgerRepository;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @InjectMocks private InviteCodeService service;

    private UUID userId, circleId;
    private User user;
    private Circle circle;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        circleId = UUID.randomUUID();

        UserProfile profile = new UserProfile();
        profile.setAlias("karan");

        user = new User();
        user.setId(userId);
        user.setProfile(profile);

        circle = Circle.builder().id(circleId).name("Runners").build();
    }

    @Test
    @DisplayName("getOrCreate returns existing code without writing a new one")
    void getOrCreate_returnsExisting() {
        InviteCode existing = InviteCode.builder().id(UUID.randomUUID()).code("karan")
                .owner(user).circle(circle).build();

        when(inviteCodeRepository.findByOwnerIdAndCircleId(userId, circleId))
                .thenReturn(Optional.of(existing));

        InviteCode result = service.getOrCreate(user, circleId);

        assertThat(result.getCode()).isEqualTo("karan");
        verify(inviteCodeRepository, never()).save(any());
    }

    @Test
    @DisplayName("getOrCreate creates code from alias when none exists")
    void getOrCreate_createsFromAlias() {
        when(inviteCodeRepository.findByOwnerIdAndCircleId(userId, circleId)).thenReturn(Optional.empty());
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, userId))
                .thenReturn(Optional.of(CircleMember.builder().build()));
        when(inviteCodeRepository.existsByCode("karan")).thenReturn(false);
        when(inviteCodeRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        InviteCode result = service.getOrCreate(user, circleId);

        assertThat(result.getCode()).isEqualTo("karan");
    }

    @Test
    @DisplayName("getOrCreate appends suffix on collision")
    void getOrCreate_suffixOnCollision() {
        when(inviteCodeRepository.findByOwnerIdAndCircleId(userId, circleId)).thenReturn(Optional.empty());
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, userId))
                .thenReturn(Optional.of(CircleMember.builder().build()));
        when(inviteCodeRepository.existsByCode("karan")).thenReturn(true);
        when(inviteCodeRepository.existsByCode("karan2")).thenReturn(true);
        when(inviteCodeRepository.existsByCode("karan3")).thenReturn(false);
        when(inviteCodeRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        InviteCode result = service.getOrCreate(user, circleId);

        assertThat(result.getCode()).isEqualTo("karan3");
    }

    @Test
    @DisplayName("attribute increments counter and writes ledger row")
    void attribute_incrementsAndWritesLedger() {
        User newUser = new User();
        newUser.setId(UUID.randomUUID());

        InviteCode ic = InviteCode.builder().id(UUID.randomUUID()).code("karan")
                .owner(user).circle(circle).successfulInstalls(0).build();

        when(inviteCodeRepository.findByCode("karan")).thenReturn(Optional.of(ic));
        when(ledgerRepository.existsByInviteCodeIdAndCreditedUserId(ic.getId(), newUser.getId()))
                .thenReturn(false);
        when(inviteCodeRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        service.attribute("karan", newUser);

        assertThat(ic.getSuccessfulInstalls()).isEqualTo(1);
        ArgumentCaptor<InviteCreditLedger> cap = ArgumentCaptor.forClass(InviteCreditLedger.class);
        verify(ledgerRepository).save(cap.capture());
        assertThat(cap.getValue().getCreditedUser()).isEqualTo(newUser);
        assertThat(cap.getValue().isRedeemed()).isFalse();
    }

    @Test
    @DisplayName("attribute is idempotent — no double credit")
    void attribute_idempotent() {
        User newUser = new User();
        newUser.setId(UUID.randomUUID());

        InviteCode ic = InviteCode.builder().id(UUID.randomUUID()).code("karan")
                .owner(user).circle(circle).successfulInstalls(1).build();

        when(inviteCodeRepository.findByCode("karan")).thenReturn(Optional.of(ic));
        when(ledgerRepository.existsByInviteCodeIdAndCreditedUserId(ic.getId(), newUser.getId()))
                .thenReturn(true);

        service.attribute("karan", newUser);

        verify(inviteCodeRepository, never()).save(any());
        verify(ledgerRepository, never()).save(any());
        assertThat(ic.getSuccessfulInstalls()).isEqualTo(1);
    }

    @Test
    @DisplayName("self-referral is silently ignored")
    void attribute_selfReferralIgnored() {
        InviteCode ic = InviteCode.builder().id(UUID.randomUUID()).code("karan")
                .owner(user).circle(circle).successfulInstalls(0).build();

        when(inviteCodeRepository.findByCode("karan")).thenReturn(Optional.of(ic));

        service.attribute("karan", user); // same user

        verify(inviteCodeRepository, never()).save(any());
        verify(ledgerRepository, never()).save(any());
        assertThat(ic.getSuccessfulInstalls()).isEqualTo(0);
    }

    @Test
    @DisplayName("attribute with unknown code is a silent no-op")
    void attribute_unknownCode_noOp() {
        when(inviteCodeRepository.findByCode("ghost")).thenReturn(Optional.empty());

        service.attribute("ghost", user);

        verify(inviteCodeRepository, never()).save(any());
        verify(ledgerRepository, never()).save(any());
    }
}
