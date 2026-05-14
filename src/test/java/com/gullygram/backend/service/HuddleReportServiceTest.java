package com.gullygram.backend.service;

import com.gullygram.backend.dto.response.HuddleReportResponse;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.Notification;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("After-action report — HuddleService")
class HuddleReportServiceTest {

    @Mock private HuddleRepository huddleRepository;
    @Mock private HuddleParticipantRepository huddleParticipantRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuthorViewService authorViewService;
    @Mock private KarmaService karmaService;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private NotificationService notificationService;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private PushNotificationService pushNotificationService;

    @InjectMocks private HuddleService huddleService;

    private UUID creatorId;
    private UUID memberAId;
    private UUID memberBId;
    private UUID memberCId;
    private UUID huddleId;
    private User creator;
    private User memberA;
    private User memberB;
    private User memberC;
    private Huddle huddle;

    @BeforeEach
    void setUp() {
        creatorId = UUID.randomUUID();
        memberAId = UUID.randomUUID();
        memberBId = UUID.randomUUID();
        memberCId = UUID.randomUUID();
        huddleId  = UUID.randomUUID();

        creator = User.builder().id(creatorId).build();
        memberA = User.builder().id(memberAId).build();
        memberB = User.builder().id(memberBId).build();
        memberC = User.builder().id(memberCId).build();

        huddle = Huddle.builder()
                .id(huddleId)
                .creator(creator)
                .title("Badminton March")
                .locationName("Whitefield")
                .status(Huddle.HuddleStatus.COMPLETED)
                .startTime(LocalDateTime.now().minusHours(2))
                .endTime(LocalDateTime.now().minusHours(1))
                .maxParticipants(10)
                .build();
    }

    private HuddleParticipant joined(User u, boolean checkedIn, LocalDateTime at) {
        return HuddleParticipant.builder()
                .id(UUID.randomUUID())
                .huddle(huddle)
                .user(u)
                .status(HuddleParticipant.ParticipantStatus.JOINED)
                .checkedIn(checkedIn)
                .checkedInAt(at)
                .build();
    }

    @Nested
    @DisplayName("getHuddleReport")
    class GetHuddleReport {

        @Test
        @DisplayName("huddle not COMPLETED → 400 BAD_REQUEST")
        void notCompleted_throws400() {
            huddle.setStatus(Huddle.HuddleStatus.OPEN);
            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> huddleService.getHuddleReport(huddleId, creatorId));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        }

        @Test
        @DisplayName("admin viewer → attendees ordered by check-in time, no-shows listed, attendance rate computed")
        void adminViewer_fullReport() {
            LocalDateTime t1 = LocalDateTime.now().minusHours(2).plusMinutes(5);
            LocalDateTime t2 = LocalDateTime.now().minusHours(2).plusMinutes(12);
            // A checked in second, B checked in first, C no-show
            HuddleParticipant pA = joined(memberA, true, t2);
            HuddleParticipant pB = joined(memberB, true, t1);
            HuddleParticipant pC = joined(memberC, false, null);

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleParticipantRepository.findByHuddleId(huddleId))
                    .thenReturn(List.of(pA, pB, pC));

            HuddleReportResponse report = huddleService.getHuddleReport(huddleId, creatorId);

            assertTrue(report.isViewerIsAdmin());
            assertEquals(3, report.getTotalJoined());
            assertEquals(2, report.getTotalCheckedIn());
            assertEquals(67, report.getAttendanceRatePercent()); // round(100 * 2/3)

            assertEquals(2, report.getAttendees().size());
            // B arrived first (t1 < t2)
            assertEquals(memberBId, report.getAttendees().get(0).getUserId());
            assertEquals(1, report.getAttendees().get(0).getArrivalPosition());
            assertEquals(memberAId, report.getAttendees().get(1).getUserId());
            assertEquals(2, report.getAttendees().get(1).getArrivalPosition());

            assertEquals(1, report.getNoShows().size());
            assertEquals(memberCId, report.getNoShows().get(0).getUserId());
            assertNull(report.getNoShows().get(0).getArrivalPosition());
        }

        @Test
        @DisplayName("non-admin participant viewer → no-shows hidden, viewer arrival position set")
        void participantViewer_noNoShows_viewerPositionSet() {
            LocalDateTime t1 = LocalDateTime.now().minusHours(2).plusMinutes(3);
            LocalDateTime t2 = LocalDateTime.now().minusHours(2).plusMinutes(9);
            HuddleParticipant pA = joined(memberA, true, t1); // arrives 1st
            HuddleParticipant pB = joined(memberB, true, t2); // arrives 2nd — this is the viewer
            HuddleParticipant pC = joined(memberC, false, null);

            // huddle has no circle → only creator is admin; memberB is a plain participant
            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleParticipantRepository.findByHuddleId(huddleId))
                    .thenReturn(List.of(pA, pB, pC));

            HuddleReportResponse report = huddleService.getHuddleReport(huddleId, memberBId);

            assertFalse(report.isViewerIsAdmin());
            assertTrue(report.getNoShows().isEmpty(), "non-admin must not see the no-show list");
            assertTrue(report.isViewerCheckedIn());
            assertEquals(2, report.getViewerArrivalPosition());
        }

        @Test
        @DisplayName("no-show viewer → viewerCheckedIn false, viewerArrivalPosition null")
        void noShowViewer_nullPosition() {
            HuddleParticipant pA = joined(memberA, true, LocalDateTime.now().minusHours(2));
            HuddleParticipant pC = joined(memberC, false, null); // viewer, didn't show

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleParticipantRepository.findByHuddleId(huddleId))
                    .thenReturn(List.of(pA, pC));

            HuddleReportResponse report = huddleService.getHuddleReport(huddleId, memberCId);

            assertFalse(report.isViewerCheckedIn());
            assertNull(report.getViewerArrivalPosition());
        }
    }

    @Nested
    @DisplayName("notifyHuddleCompleted")
    class NotifyHuddleCompleted {

        @Test
        @DisplayName("creator + each joined participant gets exactly one HUDDLE_ENDED notification (no duplicate for creator)")
        void notifiesCreatorAndParticipants_noDuplicate() {
            // creator is also a participant; A and B joined; C left (should be skipped)
            HuddleParticipant pCreator = joined(creator, true, LocalDateTime.now().minusHours(2));
            HuddleParticipant pA = joined(memberA, true, LocalDateTime.now().minusHours(2));
            HuddleParticipant pB = joined(memberB, false, null);
            HuddleParticipant pC = HuddleParticipant.builder()
                    .id(UUID.randomUUID()).huddle(huddle).user(memberC)
                    .status(HuddleParticipant.ParticipantStatus.LEFT).checkedIn(false).build();

            when(huddleParticipantRepository.findByHuddleId(huddleId))
                    .thenReturn(List.of(pCreator, pA, pB, pC));

            huddleService.notifyHuddleCompleted(huddle);

            ArgumentCaptor<UUID> userCaptor = ArgumentCaptor.forClass(UUID.class);
            ArgumentCaptor<Notification.NotificationType> typeCaptor =
                    ArgumentCaptor.forClass(Notification.NotificationType.class);

            // creator + A + B = 3 recipients, creator only once
            verify(notificationService, times(3))
                    .createNotification(userCaptor.capture(), typeCaptor.capture(), any(), any(), any(), any());

            List<UUID> notified = userCaptor.getAllValues();
            assertEquals(3, notified.size());
            assertEquals(1, notified.stream().filter(creatorId::equals).count(), "creator notified exactly once");
            assertTrue(notified.contains(memberAId));
            assertTrue(notified.contains(memberBId));
            assertFalse(notified.contains(memberCId), "LEFT participant must not be notified");
            assertTrue(typeCaptor.getAllValues().stream()
                    .allMatch(t -> t == Notification.NotificationType.HUDDLE_ENDED));
        }

        @Test
        @DisplayName("message wording differs for creator vs participant")
        void messageWording_creatorVsParticipant() {
            HuddleParticipant pA = joined(memberA, true, LocalDateTime.now().minusHours(2));
            when(huddleParticipantRepository.findByHuddleId(huddleId)).thenReturn(List.of(pA));

            huddleService.notifyHuddleCompleted(huddle);

            ArgumentCaptor<UUID> userCaptor = ArgumentCaptor.forClass(UUID.class);
            ArgumentCaptor<String> msgCaptor = ArgumentCaptor.forClass(String.class);
            verify(notificationService, times(2))
                    .createNotification(userCaptor.capture(), any(), any(), any(), any(), msgCaptor.capture());

            for (int i = 0; i < userCaptor.getAllValues().size(); i++) {
                UUID uid = userCaptor.getAllValues().get(i);
                String msg = msgCaptor.getAllValues().get(i);
                assertTrue(msg.contains("Badminton March"));
                if (uid.equals(creatorId)) {
                    assertTrue(msg.toLowerCase().contains("report"), "creator message mentions the report");
                } else {
                    assertTrue(msg.toLowerCase().contains("wrapped up"), "participant message says it wrapped up");
                }
            }
        }
    }
}
