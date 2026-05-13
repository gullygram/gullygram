package com.gullygram.backend.service;

import com.gullygram.backend.dto.response.LeaderboardResponse;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.HuddleParticipant;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Weekly leaderboard for a circle, four lanes in one response:
 *
 * <ul>
 *   <li><b>distance</b> — Σ km submitted via Strava-paste or manual, per user.</li>
 *   <li><b>pace</b>     — fastest pace (min seconds/km) per user.</li>
 *   <li><b>attendance</b> — distinct huddles checked into this week, per user.</li>
 *   <li><b>streak</b>   — daily-streak length from {@code User.streakCount}.</li>
 * </ul>
 *
 * <p>The first three lanes are computed from a single fetch of all
 * participant rows for the circle's huddles that ended in the current ISO
 * week — aggregation happens in-memory. Cheap at the data volumes a
 * single-circle weekly slice will ever produce, and it keeps the SQL
 * shape simple while we figure out what actually matters for the recap
 * card.
 */
@Service
@RequiredArgsConstructor
public class LeaderboardService {

    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final HuddleParticipantRepository huddleParticipantRepository;
    private final Clock clock;

    /** Top N rows shown per lane. Tunable later; 20 is plenty for a circle of dozens. */
    private static final int LANE_LIMIT = 20;

    @Transactional(readOnly = true)
    public LeaderboardResponse getCircleLeaderboardForCurrentWeek(UUID circleId) {
        if (!circleRepository.existsById(circleId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Circle not found");
        }

        LocalDate today = LocalDate.now(clock);
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(7); // exclusive upper bound

        List<HuddleParticipant> rows = huddleParticipantRepository
                .findByCircleAndHuddleEndedBetween(
                        circleId,
                        weekStart.atStartOfDay(),
                        weekEnd.atStartOfDay());

        // --- Distance lane: sum of km per user, only when run data exists ---
        Map<UUID, BigDecimal> distanceByUser = new HashMap<>();
        Map<UUID, Integer> bestPaceByUser = new HashMap<>();
        Map<UUID, Integer> attendanceByUser = new HashMap<>();
        Map<UUID, User> userById = new HashMap<>();

        for (HuddleParticipant p : rows) {
            User u = p.getUser();
            UUID uid = u.getId();
            userById.put(uid, u);

            // Attendance counts every checked-in huddle for this circle this week.
            if (Boolean.TRUE.equals(p.getCheckedIn())) {
                attendanceByUser.merge(uid, 1, Integer::sum);
            }

            // Distance + pace require a run submission. Non-Strava members
            // who never logged a run are silently skipped on these two lanes
            // but still surface on attendance/streak — the soft-gate.
            if (p.getRunDistanceKm() != null) {
                distanceByUser.merge(uid, p.getRunDistanceKm(), BigDecimal::add);
            }
            if (p.getRunPaceSecondsPerKm() != null) {
                bestPaceByUser.merge(uid, p.getRunPaceSecondsPerKm(), Math::min);
            }
        }

        // Streak lane sources off all members of the circle (not just runners
        // this week) — coming back next week is itself a leaderboard event.
        List<CircleMember> members = circleMemberRepository.findByCircleId(circleId);
        for (CircleMember m : members) {
            userById.putIfAbsent(m.getUser().getId(), m.getUser());
        }

        return LeaderboardResponse.builder()
                .weekStart(weekStart)
                .weekEnd(weekEnd.minusDays(1)) // inclusive Sunday for display
                .distance(buildDistanceLane(distanceByUser, userById))
                .pace(buildPaceLane(bestPaceByUser, userById))
                .attendance(buildAttendanceLane(attendanceByUser, userById))
                .streak(buildStreakLane(members))
                .build();
    }

    // ---- Lane builders -----------------------------------------------------

    private List<LeaderboardResponse.Row> buildDistanceLane(
            Map<UUID, BigDecimal> totals, Map<UUID, User> userById) {
        List<Map.Entry<UUID, BigDecimal>> sorted = totals.entrySet().stream()
                .sorted(Map.Entry.<UUID, BigDecimal>comparingByValue().reversed())
                .limit(LANE_LIMIT)
                .collect(Collectors.toList());

        List<LeaderboardResponse.Row> rows = new ArrayList<>(sorted.size());
        int rank = 1;
        for (Map.Entry<UUID, BigDecimal> e : sorted) {
            User u = userById.get(e.getKey());
            rows.add(baseRow(rank++, u).totalDistanceKm(e.getValue()).build());
        }
        return rows;
    }

    private List<LeaderboardResponse.Row> buildPaceLane(
            Map<UUID, Integer> bestPace, Map<UUID, User> userById) {
        List<Map.Entry<UUID, Integer>> sorted = bestPace.entrySet().stream()
                .sorted(Map.Entry.comparingByValue()) // lower seconds/km = faster
                .limit(LANE_LIMIT)
                .collect(Collectors.toList());

        List<LeaderboardResponse.Row> rows = new ArrayList<>(sorted.size());
        int rank = 1;
        for (Map.Entry<UUID, Integer> e : sorted) {
            User u = userById.get(e.getKey());
            rows.add(baseRow(rank++, u).bestPaceSecondsPerKm(e.getValue()).build());
        }
        return rows;
    }

    private List<LeaderboardResponse.Row> buildAttendanceLane(
            Map<UUID, Integer> attended, Map<UUID, User> userById) {
        List<Map.Entry<UUID, Integer>> sorted = attended.entrySet().stream()
                .sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed())
                .limit(LANE_LIMIT)
                .collect(Collectors.toList());

        List<LeaderboardResponse.Row> rows = new ArrayList<>(sorted.size());
        int rank = 1;
        for (Map.Entry<UUID, Integer> e : sorted) {
            User u = userById.get(e.getKey());
            rows.add(baseRow(rank++, u).huddlesAttended(e.getValue()).build());
        }
        return rows;
    }

    private List<LeaderboardResponse.Row> buildStreakLane(List<CircleMember> members) {
        List<CircleMember> ranked = members.stream()
                .filter(m -> m.getUser().getStreakCount() != null && m.getUser().getStreakCount() > 0)
                .sorted(Comparator.comparingInt(
                        (CircleMember m) -> m.getUser().getStreakCount()).reversed())
                .limit(LANE_LIMIT)
                .collect(Collectors.toList());

        List<LeaderboardResponse.Row> rows = new ArrayList<>(ranked.size());
        int rank = 1;
        for (CircleMember m : ranked) {
            rows.add(baseRow(rank++, m.getUser())
                    .streakDays(m.getUser().getStreakCount())
                    .build());
        }
        return rows;
    }

    private LeaderboardResponse.Row.RowBuilder baseRow(int rank, User u) {
        UserProfile profile = u.getProfile();
        return LeaderboardResponse.Row.builder()
                .rank(rank)
                .userId(u.getId())
                .alias(profile != null ? profile.getAlias() : null)
                .avatarUrl(profile != null ? profile.getAvatarUrlAlias() : null);
    }
}
