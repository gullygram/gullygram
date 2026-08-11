package com.gullygram.backend.scheduler;

import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.service.PushNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Branching tests for the T-2h / previous-evening reminder logic. We mock the
 * repository so we can pin exactly which huddles the scheduler "finds" in each
 * window, and assert which path fires the push and stamps {@code reminderSentAt}.
 *
 * <p>JVM wall-clock matters for the {@code now.getHour() >= 20} check, so we
 * test scenarios that work regardless of when the suite happens to run.
 */
@ExtendWith(MockitoExtension.class)
class HuddleReminderSchedulerTest {

    @Mock private HuddleRepository huddleRepository;
    @Mock private PushNotificationService pushNotificationService;
    @InjectMocks private HuddleReminderScheduler scheduler;

    private UUID creatorId;

    @BeforeEach
    void setUp() {
        creatorId = UUID.randomUUID();
    }

    private Huddle huddle(LocalDateTime startTime) {
        com.gullygram.backend.entity.User creator = new com.gullygram.backend.entity.User();
        creator.setId(creatorId);
        return Huddle.builder()
                .id(UUID.randomUUID())
                .title("Morning Cricket")
                .startTime(startTime)
                .endTime(startTime.plusHours(1))
                .status(Huddle.HuddleStatus.OPEN)
                .creator(creator)
                .build();
    }

    @Test
    @DisplayName("Normal path: huddle starting at 10 AM gets T-2h push; reminder stamped")
    void normalPath_morningHuddleTriggersPush() {
        // Huddle starts at 10 AM "today" — well outside the early-morning bracket.
        LocalDateTime tenAm = LocalDate10am();
        Huddle h = huddle(tenAm);

        // Scheduler asks for [now+115, now+125); we return our huddle on the FIRST call
        // (the normal path) and empty on the SECOND call (early-morning path).
        when(huddleRepository.findHuddlesForReminder(any(), any()))
                .thenReturn(List.of(h))
                .thenReturn(List.of());

        scheduler.sendReminders();

        // Push fires once
        verify(pushNotificationService, times(1))
                .sendPushToUser(eq(creatorId), anyString(), anyString(), anyMap());
        // reminderSentAt stamped
        assertThat(h.getReminderSentAt()).isNotNull();
    }

    @Test
    @DisplayName("Early-morning huddle (6 AM) is filtered OUT of the normal T-2h path")
    void normalPath_skipsEarlyMorningHuddle() {
        // Pretend repo returns a 6 AM huddle for the T-2h window query (e.g.
        // it's 4 AM right now). Scheduler should NOT fire on the normal path
        // because start.hour < 8.
        Huddle h = huddle(LocalDate.now().atTime(6, 0));

        when(huddleRepository.findHuddlesForReminder(any(), any()))
                .thenReturn(List.of(h))   // normal-path call
                .thenReturn(List.of());   // early-path call (we test that separately)

        scheduler.sendReminders();

        // Whether the early-path call runs depends on the wall clock (now.hour >= 20).
        // Regardless: the 6 AM huddle must NOT have been pushed via the normal path
        // alone. So if reminderSentAt is null, that's a clean "filtered out" outcome.
        // If it's set, it was set via the early path — which is also acceptable iff
        // wall-clock is in the evening AND the early path returned our huddle (it
        // didn't, we stubbed empty). So reminderSentAt should be null.
        if (LocalDateTime.now().getHour() >= 20) {
            // Wall clock is evening; early-path query was made. We stubbed it empty
            // so still no push.
            verify(pushNotificationService, never())
                    .sendPushToUser(any(), anyString(), anyString(), anyMap());
        } else {
            verify(pushNotificationService, never())
                    .sendPushToUser(any(), anyString(), anyString(), anyMap());
        }
        assertThat(h.getReminderSentAt()).isNull();
    }

    @Test
    @DisplayName("De-dupe: same huddle from both queries fires once")
    void deDupesAcrossPaths() {
        // Construct a huddle that could theoretically appear in both result sets
        // (shouldn't with normal SQL but the scheduler should still de-dupe).
        LocalDateTime tenAm = LocalDate10am();
        Huddle h = huddle(tenAm);

        when(huddleRepository.findHuddlesForReminder(any(), any()))
                .thenReturn(List.of(h))
                .thenReturn(List.of(h));   // same huddle in both calls

        scheduler.sendReminders();

        verify(pushNotificationService, times(1))
                .sendPushToUser(eq(creatorId), anyString(), anyString(), anyMap());
    }

    @Test
    @DisplayName("Push body says 'starts in 2h' for normal-path huddles")
    void normalPath_bodyCopy() {
        Huddle h = huddle(LocalDate10am());
        when(huddleRepository.findHuddlesForReminder(any(), any()))
                .thenReturn(List.of(h))
                .thenReturn(List.of());

        scheduler.sendReminders();

        ArgumentCaptor<String> bodyCap = ArgumentCaptor.forClass(String.class);
        verify(pushNotificationService).sendPushToUser(eq(creatorId), anyString(), bodyCap.capture(), anyMap());
        assertThat(bodyCap.getValue()).contains("starts in 2h");
    }

    @Test
    @DisplayName("Stamp guards against re-fire even if push throws")
    void stampGuardAgainstReFire() {
        Huddle h = huddle(LocalDate10am());
        when(huddleRepository.findHuddlesForReminder(any(), any()))
                .thenReturn(List.of(h))
                .thenReturn(List.of());
        // Push throws — scheduler must still stamp so we don't retry every 5 minutes.
        org.mockito.Mockito.doThrow(new RuntimeException("FCM exploded"))
                .when(pushNotificationService).sendPushToUser(any(), anyString(), anyString(), anyMap());

        scheduler.sendReminders();

        assertThat(h.getReminderSentAt())
                .as("reminderSentAt must be stamped even when push fails, to prevent re-fire loops")
                .isNotNull();
    }

    private static LocalDateTime LocalDate10am() {
        return java.time.LocalDate.now().atTime(10, 0);
    }
}
