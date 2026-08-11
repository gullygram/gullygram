package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateChallengeRequest;
import com.gullygram.backend.dto.request.LogRunRequest;
import com.gullygram.backend.dto.response.ChallengeResponse;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleChallenge;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.ChallengeRunLog;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.ChallengeRunLogRepository;
import com.gullygram.backend.repository.CircleChallengeRepository;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Circle challenges. The owner/admin defines a challenge, it is posted to the
 * circle (broadcast), and members self-log runs toward it (no session / no QR).
 * Standings sum each member's logged distance; the top 3 are winners. Pace-
 * implausible logs are flagged (kept in standings but surfaced for review).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChallengeService {

    private static final int WINNER_COUNT = 3;
    /** Faster than this sustained pace (seconds/km) is implausible → flag. ~2:30/km. */
    private static final int MIN_PLAUSIBLE_PACE = 150;

    private final CircleChallengeRepository challengeRepository;
    private final ChallengeRunLogRepository runLogRepository;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final CircleService circleService;

    @Transactional
    public ChallengeResponse createChallenge(User caller, UUID circleId, CreateChallengeRequest req) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Circle not found"));
        requireOperator(circleId, caller);

        if (req.getEndDate().isBefore(req.getStartDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date must be on or after start date");
        }
        if (req.getGoalValue() != null && req.getGoalValue().signum() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Goal cannot be negative");
        }

        CircleChallenge ch = CircleChallenge.builder()
                .circle(circle)
                .title(req.getTitle().trim())
                .description(req.getDescription())
                .metric(req.getMetric() != null ? req.getMetric() : CircleChallenge.Metric.DISTANCE)
                .goalValue(req.getGoalValue())
                .collectiveGoal(req.getCollectiveGoal())
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .reward(req.getReward())
                .status(CircleChallenge.Status.ACTIVE)
                .createdBy(caller)
                .build();
        ch = challengeRepository.save(ch);

        String msg = "🏁 New challenge: " + ch.getTitle()
                + (ch.getReward() != null && !ch.getReward().isBlank() ? " — " + ch.getReward() : "");
        try {
            circleService.broadcastToMembers(caller, circleId, msg);
        } catch (Exception e) {
            log.warn("Challenge {} created but broadcast failed: {}", ch.getId(), e.getMessage());
        }
        return mapToResponse(ch, caller);
    }

    /** Any circle member can self-log a run toward the active challenge. */
    @Transactional
    public ChallengeResponse logRun(User caller, UUID circleId, UUID challengeId, LogRunRequest req) {
        CircleChallenge ch = challengeRepository.findById(challengeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Challenge not found"));
        if (!ch.getCircle().getId().equals(circleId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Challenge does not belong to this circle");
        }
        if (ch.getStatus() != CircleChallenge.Status.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Challenge has ended");
        }
        circleMemberRepository.findByCircleIdAndUserId(circleId, caller.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Join the circle to log a run"));

        Integer pace = null;
        boolean flagged = false;
        String reason = null;
        if (req.getDurationSeconds() != null && req.getDistanceKm().signum() > 0) {
            pace = BigDecimal.valueOf(req.getDurationSeconds())
                    .divide(req.getDistanceKm(), 0, RoundingMode.HALF_UP).intValue();
            if (pace < MIN_PLAUSIBLE_PACE) {
                flagged = true;
                reason = "Unusually fast pace (" + (pace / 60) + ":" + String.format("%02d", pace % 60) + "/km)";
            }
        }

        runLogRepository.save(ChallengeRunLog.builder()
                .challenge(ch).user(caller)
                .distanceKm(req.getDistanceKm())
                .durationSeconds(req.getDurationSeconds())
                .paceSecondsPerKm(pace)
                .source("MANUAL")
                .flagged(flagged)
                .flagReason(reason)
                .build());

        return mapToResponse(ch, caller);
    }

    /** Owner/admin removes a (usually flagged) run from the challenge. */
    @Transactional
    public ChallengeResponse removeRun(User caller, UUID circleId, UUID challengeId, UUID logId) {
        CircleChallenge ch = challengeRepository.findById(challengeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Challenge not found"));
        requireOperator(circleId, caller);
        ChallengeRunLog runLog = runLogRepository.findById(logId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Run not found"));
        if (!runLog.getChallenge().getId().equals(challengeId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Run does not belong to this challenge");
        }
        runLogRepository.delete(runLog);
        return mapToResponse(ch, caller);
    }

    @Transactional(readOnly = true)
    public ChallengeResponse getActiveChallenge(UUID circleId, User caller) {
        return challengeRepository
                .findFirstByCircleIdAndStatusOrderByStartDateDesc(circleId, CircleChallenge.Status.ACTIVE)
                .map(ch -> mapToResponse(ch, caller))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<ChallengeResponse> listChallenges(UUID circleId, User caller) {
        return challengeRepository.findByCircleIdOrderByStartDateDesc(circleId).stream()
                .map(ch -> mapToResponse(ch, caller))
                .collect(Collectors.toList());
    }

    @Transactional
    public ChallengeResponse closeChallenge(User caller, UUID challengeId) {
        CircleChallenge ch = challengeRepository.findById(challengeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Challenge not found"));
        requireOperator(ch.getCircle().getId(), caller);
        ch.setStatus(CircleChallenge.Status.CLOSED);
        ch = challengeRepository.save(ch);
        return mapToResponse(ch, caller);
    }

    // ── internals ──

    private void requireOperator(UUID circleId, User caller) {
        CircleMember m = circleMemberRepository.findByCircleIdAndUserId(circleId, caller.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member of this circle"));
        if (m.getRole() != CircleMember.CircleRole.OWNER && m.getRole() != CircleMember.CircleRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner or an admin can manage challenges");
        }
    }

    private ChallengeResponse mapToResponse(CircleChallenge ch, User caller) {
        List<ChallengeRunLog> logs = runLogRepository.findByChallengeId(ch.getId());

        Map<UUID, BigDecimal> valueByUser = new LinkedHashMap<>();
        Map<UUID, User> userById = new HashMap<>();
        Map<UUID, Boolean> flaggedByUser = new HashMap<>();
        List<ChallengeResponse.FlaggedRun> flaggedRuns = new ArrayList<>();
        for (ChallengeRunLog rl : logs) {
            UUID uid = rl.getUser().getId();
            valueByUser.merge(uid, rl.getDistanceKm(), BigDecimal::add);  // flagged runs still count
            userById.putIfAbsent(uid, rl.getUser());
            if (rl.isFlagged()) {
                flaggedByUser.put(uid, true);
                var pf = rl.getUser().getProfile();
                flaggedRuns.add(ChallengeResponse.FlaggedRun.builder()
                        .logId(rl.getId()).userId(uid)
                        .alias(pf != null ? pf.getAlias() : null)
                        .realName(pf != null ? pf.getRealName() : null)
                        .distanceKm(rl.getDistanceKm())
                        .reason(rl.getFlagReason())
                        .build());
            }
        }

        List<Map.Entry<UUID, BigDecimal>> ranked = new ArrayList<>(valueByUser.entrySet());
        ranked.sort(Comparator.comparing((Map.Entry<UUID, BigDecimal> e) -> e.getValue()).reversed());

        List<ChallengeResponse.Standing> standings = new ArrayList<>();
        BigDecimal clubTotal = BigDecimal.ZERO;
        Integer myRank = null;
        BigDecimal myValue = BigDecimal.ZERO;
        int rank = 1;
        for (Map.Entry<UUID, BigDecimal> e : ranked) {
            User u = userById.get(e.getKey());
            var profile = u.getProfile();
            standings.add(ChallengeResponse.Standing.builder()
                    .rank(rank).userId(e.getKey())
                    .alias(profile != null ? profile.getAlias() : null)
                    .realName(profile != null ? profile.getRealName() : null)
                    .value(e.getValue())
                    .winner(rank <= WINNER_COUNT)
                    .flagged(flaggedByUser.getOrDefault(e.getKey(), false))
                    .build());
            clubTotal = clubTotal.add(e.getValue());
            if (caller != null && e.getKey().equals(caller.getId())) {
                myRank = rank;
                myValue = e.getValue();
            }
            rank++;
        }

        int daysLeft = (int) Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), ch.getEndDate()));
        return ChallengeResponse.builder()
                .id(ch.getId())
                .title(ch.getTitle())
                .description(ch.getDescription())
                .metric(ch.getMetric().name())
                .reward(ch.getReward())
                .status(ch.getStatus().name())
                .startDate(ch.getStartDate().toString())
                .endDate(ch.getEndDate().toString())
                .daysLeft(daysLeft)
                .goalValue(ch.getGoalValue())
                .collectiveGoal(ch.getCollectiveGoal())
                .myValue(myValue)
                .myRank(myRank)
                .myPct(pct(myValue, ch.getGoalValue()))
                .clubTotal(clubTotal)
                .clubPct(pct(clubTotal, ch.getCollectiveGoal()))
                .standings(standings)
                .flaggedRuns(flaggedRuns)
                .build();
    }

    private static Integer pct(BigDecimal value, BigDecimal target) {
        if (target == null || target.signum() <= 0) return null;
        int p = value.multiply(BigDecimal.valueOf(100))
                .divide(target, 0, RoundingMode.FLOOR).intValue();
        return Math.min(100, Math.max(0, p));
    }
}
