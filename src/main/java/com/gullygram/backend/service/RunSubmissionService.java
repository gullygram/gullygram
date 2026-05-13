package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.SubmitRunRequest;
import com.gullygram.backend.dto.response.RunSubmissionResponse;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import com.gullygram.backend.repository.HuddleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stores per-runner distance/time after a huddle ends and feeds the
 * after-action report and leaderboards.
 *
 * <h3>Two input paths, one canonical row</h3>
 * <ul>
 *   <li><b>Strava paste:</b> runner pastes an activity URL and types their
 *       distance + time alongside. The URL is parsed for an activity id and
 *       both URL and id are persisted; the typed numbers are trusted for v0.
 *       (v1 will auto-import the numbers from Strava via OAuth + webhook
 *       and ignore the typed values when present.)</li>
 *   <li><b>Manual:</b> runner just types distance + time. No Strava link.</li>
 * </ul>
 *
 * <p>Either way we end up with a single set of canonical fields on the
 * participant row, which keeps the leaderboard service free of source-
 * specific branching.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RunSubmissionService {

    private final HuddleRepository huddleRepository;
    private final HuddleParticipantRepository huddleParticipantRepository;

    /**
     * Matches a Strava activity URL and captures the numeric id. Tolerant
     * to trailing slashes, querystrings, and the http/https split. Any
     * non-matching url is rejected at submission time.
     */
    private static final Pattern STRAVA_URL = Pattern.compile(
            "^https?://(?:www\\.)?strava\\.com/activities/(\\d+)(?:[/?#].*)?$",
            Pattern.CASE_INSENSITIVE);

    @Transactional
    public RunSubmissionResponse submit(UUID huddleId, UUID userId, SubmitRunRequest req) {
        Huddle huddle = huddleRepository.findById(huddleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Huddle not found"));

        HuddleParticipant participant = huddleParticipantRepository
                .findByHuddleIdAndUserId(huddleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "You must have joined the huddle to log a run"));

        if (participant.getStatus() != HuddleParticipant.ParticipantStatus.JOINED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not an active participant");
        }

        // Submissions only make sense after the huddle has started (otherwise
        // someone could pre-log a run before the meetup even happens).
        if (huddle.getStartTime().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot submit a run before the huddle starts");
        }

        // Resolve source + parsed activity id. Either pathway must end with
        // distance + duration populated; the leaderboard math depends on it.
        String stravaUrl = trimOrNull(req.getStravaUrl());
        Long activityId = null;
        HuddleParticipant.RunSource source;

        if (stravaUrl != null) {
            Matcher m = STRAVA_URL.matcher(stravaUrl);
            if (!m.matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Strava URL must look like https://www.strava.com/activities/<id>");
            }
            activityId = Long.parseLong(m.group(1));
            source = HuddleParticipant.RunSource.STRAVA_LINK;
        } else {
            source = HuddleParticipant.RunSource.MANUAL;
        }

        if (req.getDistanceKm() == null || req.getDurationSeconds() == null) {
            // For v0 we ask for typed numbers in both paths. When v1 auto-import
            // ships, the Strava path will populate these from the API and this
            // requirement loosens.
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Distance and duration are required");
        }

        int paceSecondsPerKm = computePace(req.getDistanceKm(), req.getDurationSeconds());

        participant.setRunDistanceKm(req.getDistanceKm());
        participant.setRunDurationSeconds(req.getDurationSeconds());
        participant.setRunPaceSecondsPerKm(paceSecondsPerKm);
        participant.setRunSource(source);
        participant.setRunStravaUrl(stravaUrl);
        participant.setRunStravaActivityId(activityId);
        participant.setRunSubmittedAt(LocalDateTime.now());

        huddleParticipantRepository.save(participant);

        log.info("Run submitted: huddle={} user={} distance={}km pace={}s/km source={}",
                huddleId, userId, req.getDistanceKm(), paceSecondsPerKm, source);

        String alias = participant.getUser().getProfile() != null
                ? participant.getUser().getProfile().getAlias() : null;

        return RunSubmissionResponse.builder()
                .huddleId(huddleId)
                .userId(userId)
                .userAlias(alias)
                .distanceKm(req.getDistanceKm())
                .durationSeconds(req.getDurationSeconds())
                .paceSecondsPerKm(paceSecondsPerKm)
                .source(source)
                .stravaUrl(stravaUrl)
                .submittedAt(participant.getRunSubmittedAt())
                .build();
    }

    /** Pace in whole seconds per km. Rounded half-up so 5:00.5 → 5:01, not 5:00. */
    static int computePace(BigDecimal distanceKm, int durationSeconds) {
        BigDecimal pace = BigDecimal.valueOf(durationSeconds)
                .divide(distanceKm, 0, RoundingMode.HALF_UP);
        return pace.intValueExact();
    }

    private static String trimOrNull(String s) {
        if (s == null) return null;
        String trimmed = s.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
