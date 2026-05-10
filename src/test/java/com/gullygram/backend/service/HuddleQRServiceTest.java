package com.gullygram.backend.service;

import com.gullygram.backend.dto.response.CheckInResponse;
import com.gullygram.backend.dto.response.QRResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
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
@DisplayName("QR Check-in — HuddleService")
class HuddleQRServiceTest {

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

    private UUID ownerId;
    private UUID memberId;
    private UUID huddleId;
    private User owner;
    private User member;
    private Huddle huddle;

    @BeforeEach
    void setUp() {
        ownerId   = UUID.randomUUID();
        memberId  = UUID.randomUUID();
        huddleId  = UUID.randomUUID();
        owner     = User.builder().id(ownerId).build();
        member    = User.builder().id(memberId).build();
        huddle    = Huddle.builder()
                .id(huddleId)
                .creator(owner)
                .title("Badminton March")
                .status(Huddle.HuddleStatus.OPEN)
                .startTime(LocalDateTime.now().plusHours(1))
                .endTime(LocalDateTime.now().plusHours(3))
                .maxParticipants(10)
                .build();
    }

    // ── generateQR ────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("generateQR")
    class GenerateQR {

        @Test
        @DisplayName("owner generates QR → token and expiry set, saved to DB")
        void owner_generatesQR_tokenAndExpirySaved() {
            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleRepository.save(any())).thenAnswer(i -> i.getArgument(0));
            when(huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId)).thenReturn(0L);
            when(huddleParticipantRepository.countByHuddleIdAndStatus(eq(huddleId), any())).thenReturn(5L);

            QRResponse response = huddleService.generateQR(huddleId, ownerId);

            assertNotNull(response.getToken(), "token must not be null");
            assertNotNull(response.getExpiresAt(), "expiresAt must not be null");
            assertTrue(response.getExpiresAt().isAfter(LocalDateTime.now()), "token should expire in the future");
            assertEquals(5, response.getTotalParticipants());
            verify(huddleRepository).save(huddle);
        }

        @Test
        @DisplayName("circle owner generates QR → token issued even though not huddle creator")
        void circleOwner_generatesQR_success() {
            UUID circleOwnerId = UUID.randomUUID();
            UUID circleId = UUID.randomUUID();

            Circle circle = Circle.builder().id(circleId).build();
            huddle.setCircle(circle);

            User circleOwnerUser = User.builder().id(circleOwnerId).build();
            CircleMember ownerMembership = CircleMember.builder()
                    .user(circleOwnerUser)
                    .circle(circle)
                    .role(CircleMember.CircleRole.OWNER)
                    .build();

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(circleMemberRepository.findByCircleId(circleId)).thenReturn(List.of(ownerMembership));
            when(huddleRepository.save(any())).thenAnswer(i -> i.getArgument(0));
            when(huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId)).thenReturn(0L);
            when(huddleParticipantRepository.countByHuddleIdAndStatus(eq(huddleId), any())).thenReturn(4L);

            QRResponse response = huddleService.generateQR(huddleId, circleOwnerId);

            assertNotNull(response.getToken(), "circle owner must receive a QR token");
            assertTrue(response.getExpiresAt().isAfter(LocalDateTime.now()));
            assertEquals(4, response.getTotalParticipants());
        }

        @Test
        @DisplayName("non-owner tries to generate QR → 403 FORBIDDEN")
        void nonOwner_generateQR_throws403() {
            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> huddleService.generateQR(huddleId, memberId));

            assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
            verify(huddleRepository, never()).save(any());
        }

        @Test
        @DisplayName("existing valid token is reused — no new token generated")
        void existingValidToken_isReused() {
            String existingToken = "existingtoken123";
            LocalDateTime futureExpiry = LocalDateTime.now().plusMinutes(10);
            huddle.setQrToken(existingToken);
            huddle.setQrExpiresAt(futureExpiry);

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId)).thenReturn(0L);
            when(huddleParticipantRepository.countByHuddleIdAndStatus(eq(huddleId), any())).thenReturn(3L);

            QRResponse response = huddleService.generateQR(huddleId, ownerId);

            assertEquals(existingToken, response.getToken(), "valid token must be reused");
            verify(huddleRepository, never()).save(any()); // no new save
        }

        @Test
        @DisplayName("force=true with valid token → new token generated anyway")
        void forceRefresh_replacesValidToken() {
            String existingToken = "stilllvalid123";
            LocalDateTime futureExpiry = LocalDateTime.now().plusMinutes(10);
            huddle.setQrToken(existingToken);
            huddle.setQrExpiresAt(futureExpiry);

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleRepository.save(any())).thenAnswer(i -> i.getArgument(0));
            when(huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId)).thenReturn(0L);
            when(huddleParticipantRepository.countByHuddleIdAndStatus(eq(huddleId), any())).thenReturn(3L);

            QRResponse response = huddleService.generateQR(huddleId, ownerId, true);

            assertNotEquals(existingToken, response.getToken(), "force=true must replace existing valid token");
            verify(huddleRepository).save(huddle);
        }

        @Test
        @DisplayName("expired token → new token generated and saved")
        void expiredToken_newTokenGenerated() {
            huddle.setQrToken("oldtoken");
            huddle.setQrExpiresAt(LocalDateTime.now().minusMinutes(1)); // expired

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleRepository.save(any())).thenAnswer(i -> i.getArgument(0));
            when(huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId)).thenReturn(0L);
            when(huddleParticipantRepository.countByHuddleIdAndStatus(eq(huddleId), any())).thenReturn(2L);

            QRResponse response = huddleService.generateQR(huddleId, ownerId);

            assertNotEquals("oldtoken", response.getToken(), "expired token must be replaced");
            verify(huddleRepository).save(huddle);
        }
    }

    // ── checkIn ───────────────────────────────────────────────────────────────

    @Nested
    @DisplayName("checkIn")
    class CheckIn {

        private String validToken;
        private HuddleParticipant participant;

        @BeforeEach
        void setUpToken() {
            validToken = "validtoken123";
            huddle.setQrToken(validToken);
            huddle.setQrExpiresAt(LocalDateTime.now().plusMinutes(10));
            huddle.setStartTime(LocalDateTime.now().plusMinutes(30)); // within 2h window

            participant = HuddleParticipant.builder()
                    .id(UUID.randomUUID())
                    .huddle(huddle)
                    .user(member)
                    .status(HuddleParticipant.ParticipantStatus.JOINED)
                    .checkedIn(false)
                    .build();
        }

        @Test
        @DisplayName("valid token + joined participant → checked in, returns arrival position")
        void validToken_joinedParticipant_checksIn() {
            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, memberId))
                    .thenReturn(Optional.of(participant));
            when(huddleParticipantRepository.save(any())).thenAnswer(i -> i.getArgument(0));
            when(huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId)).thenReturn(3L);

            CheckInResponse response = huddleService.checkIn(huddleId, memberId, validToken);

            assertTrue(participant.getCheckedIn(), "participant must be marked checked in");
            assertNotNull(participant.getCheckedInAt());
            assertEquals(3, response.getArrivalPosition());
            assertEquals(3, response.getTotalCheckedIn());
        }

        @Test
        @DisplayName("wrong token → 400 BAD_REQUEST")
        void wrongToken_throws400() {
            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> huddleService.checkIn(huddleId, memberId, "wrongtoken"));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            assertTrue(ex.getReason().contains("Invalid QR code"));
        }

        @Test
        @DisplayName("expired token → 400 BAD_REQUEST with expiry message")
        void expiredToken_throws400() {
            huddle.setQrExpiresAt(LocalDateTime.now().minusMinutes(1));
            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> huddleService.checkIn(huddleId, memberId, validToken));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            assertTrue(ex.getReason().contains("expired"));
        }

        @Test
        @DisplayName("check-in before 24h window → 400 BAD_REQUEST")
        void tooEarlyCheckIn_throws400() {
            huddle.setStartTime(LocalDateTime.now().plusHours(25)); // more than 24h away
            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> huddleService.checkIn(huddleId, memberId, validToken));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            assertTrue(ex.getReason().contains("24 hours before"));
        }

        @Test
        @DisplayName("non-participant tries to check in → 403 FORBIDDEN")
        void nonParticipant_throws403() {
            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, memberId))
                    .thenReturn(Optional.empty());

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> huddleService.checkIn(huddleId, memberId, validToken));

            assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
            assertTrue(ex.getReason().contains("join the huddle"));
        }

        @Test
        @DisplayName("already checked-in participant → idempotent, returns current count")
        void alreadyCheckedIn_idempotentResponse() {
            participant.setCheckedIn(true);
            participant.setCheckedInAt(LocalDateTime.now().minusMinutes(5));

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, memberId))
                    .thenReturn(Optional.of(participant));
            when(huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId)).thenReturn(2L);

            CheckInResponse response = huddleService.checkIn(huddleId, memberId, validToken);

            assertEquals(2, response.getTotalCheckedIn());
            verify(huddleParticipantRepository, never()).save(any()); // no duplicate save
        }
    }

    // ── getCheckinStatus ──────────────────────────────────────────────────────

    @Nested
    @DisplayName("getCheckinStatus")
    class GetCheckinStatus {

        @Test
        @DisplayName("owner gets status → returns checked-in count and total")
        void owner_getsStatus() {
            String token = "sometoken";
            huddle.setQrToken(token);
            huddle.setQrExpiresAt(LocalDateTime.now().plusMinutes(5));

            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
            when(huddleParticipantRepository.countByHuddleIdAndCheckedInTrue(huddleId)).thenReturn(4L);
            when(huddleParticipantRepository.countByHuddleIdAndStatus(eq(huddleId), any())).thenReturn(8L);

            QRResponse response = huddleService.getCheckinStatus(huddleId, ownerId);

            assertEquals(4, response.getCheckedInCount());
            assertEquals(8, response.getTotalParticipants());
        }

        @Test
        @DisplayName("non-owner requests status → 403 FORBIDDEN")
        void nonOwner_getsStatus_throws403() {
            when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> huddleService.getCheckinStatus(huddleId, memberId));

            assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        }
    }
}
