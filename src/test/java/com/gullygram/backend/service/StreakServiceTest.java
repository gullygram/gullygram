package com.gullygram.backend.service;

import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Streak rule contract — exercised against a Clock pinned to a known
 * Thursday so "this ISO week" / "last week" math is unambiguous.
 */
@ExtendWith(MockitoExtension.class)
class StreakServiceTest {

    /** Thursday, 14 May 2026 — middle of an ISO week (Mon 11 → Sun 17). */
    private static final LocalDate TODAY = LocalDate.of(2026, 5, 14);

    @Mock private UserRepository userRepository;
    private StreakService streakService;
    private UUID userId;

    @BeforeEach
    void setUp() {
        Clock fixed = Clock.fixed(TODAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        streakService = new StreakService(userRepository, fixed);
        userId = UUID.randomUUID();
    }

    private User newUser(Integer count, LocalDate lastAction, LocalDate graceUsedAt) {
        User u = new User();
        u.setId(userId);
        u.setStreakCount(count);
        u.setStreakLastActionDate(lastAction);
        u.setStreakGraceUsedAt(graceUsedAt);
        return u;
    }

    private User capturedSave() {
        ArgumentCaptor<User> cap = ArgumentCaptor.forClass(User.class);
        org.mockito.Mockito.verify(userRepository).save(cap.capture());
        return cap.getValue();
    }

    @Test
    @DisplayName("first ever action → streak starts at 1")
    void firstAction_startsAtOne() {
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(newUser(0, null, null)));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        int result = streakService.tick(userId);

        assertThat(result).isEqualTo(1);
        assertThat(capturedSave().getStreakLastActionDate()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("acting two days in a row → streak += 1")
    void consecutiveDay_increments() {
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(newUser(4, TODAY.minusDays(1), null)));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        int result = streakService.tick(userId);

        assertThat(result).isEqualTo(5);
        assertThat(capturedSave().getStreakLastActionDate()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("already acted today → idempotent, no state change")
    void sameDay_noop() {
        User u = newUser(7, TODAY, null);
        when(userRepository.findById(userId)).thenReturn(Optional.of(u));

        int result = streakService.tick(userId);

        assertThat(result).isEqualTo(7);
        org.mockito.Mockito.verify(userRepository, org.mockito.Mockito.never()).save(any());
    }

    @Test
    @DisplayName("missed yesterday + grace untouched → grace saves the streak")
    void missedOneDay_graceAvailable_streakSurvives() {
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(newUser(3, TODAY.minusDays(2), null)));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        int result = streakService.tick(userId);

        assertThat(result).isEqualTo(4);
        User saved = capturedSave();
        assertThat(saved.getStreakGraceUsedAt()).isEqualTo(TODAY.minusDays(1));
        assertThat(saved.getStreakLastActionDate()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("missed yesterday + grace already used this week → streak resets to 1")
    void missedOneDay_graceSpentThisWeek_resets() {
        // Grace used on Monday of this same ISO week (11 May).
        LocalDate thisWeekMonday = LocalDate.of(2026, 5, 11);
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(newUser(9, TODAY.minusDays(2), thisWeekMonday)));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        int result = streakService.tick(userId);

        assertThat(result).isEqualTo(1);
    }

    @Test
    @DisplayName("missed yesterday + grace used last week → grace is fresh, streak survives")
    void missedOneDay_graceFromLastWeek_refreshed() {
        // Last week's Monday (4 May 2026). New ISO week resets grace.
        LocalDate lastWeekMonday = LocalDate.of(2026, 5, 4);
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(newUser(9, TODAY.minusDays(2), lastWeekMonday)));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        int result = streakService.tick(userId);

        assertThat(result).isEqualTo(10);
        assertThat(capturedSave().getStreakGraceUsedAt()).isEqualTo(TODAY.minusDays(1));
    }

    @Test
    @DisplayName("gap of 3+ days → reset regardless of grace")
    void longGap_resetsToOne() {
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(newUser(12, TODAY.minusDays(5), null)));
        when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        int result = streakService.tick(userId);

        assertThat(result).isEqualTo(1);
    }

    @Test
    @DisplayName("missing user → returns 0, no save")
    void unknownUser_returnsZero() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        int result = streakService.tick(userId);

        assertThat(result).isEqualTo(0);
        org.mockito.Mockito.verify(userRepository, org.mockito.Mockito.never()).save(any());
    }
}
