package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.SubmitRunRequest;
import com.gullygram.backend.dto.response.RunSubmissionResponse;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunSubmissionServiceTest {

    @Mock private HuddleRepository huddleRepository;
    @Mock private HuddleParticipantRepository huddleParticipantRepository;
    @InjectMocks private RunSubmissionService service;

    private UUID huddleId;
    private UUID userId;
    private Huddle huddle;
    private HuddleParticipant participant;

    @BeforeEach
    void setUp() {
        huddleId = UUID.randomUUID();
        userId = UUID.randomUUID();

        User u = new User();
        u.setId(userId);

        huddle = new Huddle();
        huddle.setId(huddleId);
        // Huddle already started so submission is allowed.
        huddle.setStartTime(LocalDateTime.now().minusHours(2));

        participant = HuddleParticipant.builder()
                .huddle(huddle)
                .user(u)
                .status(HuddleParticipant.ParticipantStatus.JOINED)
                .checkedIn(true)
                .build();
    }

    private SubmitRunRequest manual(double km, int seconds) {
        SubmitRunRequest r = new SubmitRunRequest();
        r.setDistanceKm(BigDecimal.valueOf(km));
        r.setDurationSeconds(seconds);
        return r;
    }

    private SubmitRunRequest withStrava(String url, double km, int seconds) {
        SubmitRunRequest r = manual(km, seconds);
        r.setStravaUrl(url);
        return r;
    }

    @Test
    @DisplayName("manual submission stores canonical fields + MANUAL source")
    void manualSubmissionStoresCanonicalFields() {
        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, userId))
                .thenReturn(Optional.of(participant));
        when(huddleParticipantRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        RunSubmissionResponse out = service.submit(huddleId, userId, manual(5.0, 1500));

        assertThat(out.getDistanceKm()).isEqualByComparingTo("5.0");
        assertThat(out.getDurationSeconds()).isEqualTo(1500);
        // 1500 / 5 = 300 s/km (5:00 pace).
        assertThat(out.getPaceSecondsPerKm()).isEqualTo(300);
        assertThat(out.getSource()).isEqualTo(HuddleParticipant.RunSource.MANUAL);
        assertThat(out.getStravaUrl()).isNull();

        ArgumentCaptor<HuddleParticipant> cap = ArgumentCaptor.forClass(HuddleParticipant.class);
        org.mockito.Mockito.verify(huddleParticipantRepository).save(cap.capture());
        assertThat(cap.getValue().getRunSource()).isEqualTo(HuddleParticipant.RunSource.MANUAL);
        assertThat(cap.getValue().getRunStravaActivityId()).isNull();
    }

    @Test
    @DisplayName("Strava URL is parsed for activity id + URL stored verbatim")
    void stravaUrlParsedAndStored() {
        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, userId))
                .thenReturn(Optional.of(participant));
        when(huddleParticipantRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        RunSubmissionResponse out = service.submit(huddleId, userId,
                withStrava("https://www.strava.com/activities/9876543210", 6.2, 1860));

        assertThat(out.getSource()).isEqualTo(HuddleParticipant.RunSource.STRAVA_LINK);
        assertThat(out.getStravaUrl()).isEqualTo("https://www.strava.com/activities/9876543210");

        ArgumentCaptor<HuddleParticipant> cap = ArgumentCaptor.forClass(HuddleParticipant.class);
        org.mockito.Mockito.verify(huddleParticipantRepository).save(cap.capture());
        assertThat(cap.getValue().getRunStravaActivityId()).isEqualTo(9_876_543_210L);
    }

    @Test
    @DisplayName("Strava URL tolerates http/no-www/trailing slash + querystring")
    void stravaUrlTolerantParsing() {
        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, userId))
                .thenReturn(Optional.of(participant));
        when(huddleParticipantRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        RunSubmissionResponse out = service.submit(huddleId, userId,
                withStrava("http://strava.com/activities/42/?utm_source=share", 5.0, 1500));

        assertThat(out.getSource()).isEqualTo(HuddleParticipant.RunSource.STRAVA_LINK);
    }

    @Test
    @DisplayName("garbage Strava URL → 400")
    void garbageStravaUrlRejected() {
        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, userId))
                .thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> service.submit(huddleId, userId,
                withStrava("https://example.com/run/42", 5.0, 1500)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Strava URL");
    }

    @Test
    @DisplayName("missing distance/duration → 400 even when Strava URL provided")
    void missingNumbersRejected() {
        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, userId))
                .thenReturn(Optional.of(participant));

        SubmitRunRequest r = new SubmitRunRequest();
        r.setStravaUrl("https://www.strava.com/activities/1");

        assertThatThrownBy(() -> service.submit(huddleId, userId, r))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("required");
    }

    @Test
    @DisplayName("non-participant → 403")
    void nonParticipantRejected() {
        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submit(huddleId, userId, manual(5.0, 1500)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("joined");
    }

    @Test
    @DisplayName("huddle not yet started → 400")
    void futureHuddleRejected() {
        huddle.setStartTime(LocalDateTime.now().plusHours(2));
        when(huddleRepository.findById(huddleId)).thenReturn(Optional.of(huddle));
        when(huddleParticipantRepository.findByHuddleIdAndUserId(huddleId, userId))
                .thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> service.submit(huddleId, userId, manual(5.0, 1500)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("before");
    }

    @Test
    @DisplayName("pace rounds half-up: 1801s over 6km → 300s/km, 1802s over 6km → 300s/km, 1803s → 301")
    void paceRoundingHalfUp() {
        // 1801 / 6 = 300.166… → round to 300
        assertThat(RunSubmissionService.computePace(new BigDecimal("6"), 1801)).isEqualTo(300);
        // 1803 / 6 = 300.5 → half-up to 301
        assertThat(RunSubmissionService.computePace(new BigDecimal("6"), 1803)).isEqualTo(301);
    }
}
