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

        // Extra Crew-lane aggregations computed from the same `rows` fetch:
        //   weekendCheckinsByUser → Weekend Warrior rule needs 100% Sat/Sun.
        //   totalCheckinsByUser   → denominator for that rule.
        Map<UUID, Integer> weekendCheckinsByUser = new HashMap<>();
        Map<UUID, Integer> totalCheckinsByUser = new HashMap<>();

        for (HuddleParticipant p : rows) {
            User u = p.getUser();
            UUID uid = u.getId();
            userById.put(uid, u);

            // Attendance counts every checked-in huddle for this circle this week.
            if (Boolean.TRUE.equals(p.getCheckedIn())) {
                attendanceByUser.merge(uid, 1, Integer::sum);
                totalCheckinsByUser.merge(uid, 1, Integer::sum);
                LocalDateTime checkInAt = p.getCheckedInAt();
                if (checkInAt != null) {
                    DayOfWeek dow = checkInAt.getDayOfWeek();
                    if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
                        weekendCheckinsByUser.merge(uid, 1, Integer::sum);
                    }
                }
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

        // For New Face / Welcome Back labels, fetch each member's first-ever
        // join and most recent pre-window check-in in one batched query.
        Map<UUID, HuddleParticipantRepository.UserActivityWindow> windowByUser = new HashMap<>();
        if (!userById.isEmpty()) {
            huddleParticipantRepository
                    .findActivityWindows(userById.keySet(), weekStart.atStartOfDay())
                    .forEach(w -> windowByUser.put(w.getUserId(), w));
        }

        List<LeaderboardResponse.CrewRow> crew = buildCrewLane(
                members,
                attendanceByUser,
                weekendCheckinsByUser,
                totalCheckinsByUser,
                windowByUser,
                weekStart.atStartOfDay());

        return LeaderboardResponse.builder()
                .weekStart(weekStart)
                .weekEnd(weekEnd.minusDays(1)) // inclusive Sunday for display
                .crew(crew)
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
            LeaderboardResponse.Row row = baseRow(rank++, u);
            row.setTotalDistanceKm(e.getValue());
            rows.add(row);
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
            LeaderboardResponse.Row row = baseRow(rank++, u);
            row.setBestPaceSecondsPerKm(e.getValue());
            rows.add(row);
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
            LeaderboardResponse.Row row = baseRow(rank++, u);
            row.setHuddlesAttended(e.getValue());
            rows.add(row);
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
            rows.add(baseRowBuilder(rank++, m.getUser())
                    .streakDays(m.getUser().getStreakCount())
                    .build());
        }
        return rows;
    }

    private LeaderboardResponse.Row.RowBuilder baseRowBuilder(int rank, User u) {
        UserProfile profile = u.getProfile();
        return LeaderboardResponse.Row.builder()
                .rank(rank)
                .userId(u.getId())
                .alias(profile != null ? profile.getAlias() : null)
                .avatarUrl(profile != null ? profile.getAvatarUrlAlias() : null);
    }

    private LeaderboardResponse.Row baseRow(int rank, User u) {
        UserProfile profile = u.getProfile();
        LeaderboardResponse.Row row = new LeaderboardResponse.Row();
        row.setRank(rank);
        row.setUserId(u.getId());
        row.setAlias(profile != null ? profile.getAlias() : null);
        row.setAvatarUrl(profile != null ? profile.getAvatarUrlAlias() : null);
        return row;
    }

    // ---- Crew lane (primary view) ------------------------------------------

    /** 14-day windows used by the New Face and Welcome Back rules. */
    private static final long NEW_FACE_WINDOW_DAYS = 14;
    private static final long WELCOME_BACK_GAP_DAYS = 14;

    /**
     * Build the inclusive Crew lane. One row per member who has either a
     * non-zero streak or at least one huddle this week. Each row gets exactly
     * one label (priority-resolved; never null because SHOWED_UP is the floor).
     */
    private List<LeaderboardResponse.CrewRow> buildCrewLane(
            List<CircleMember> members,
            Map<UUID, Integer> huddlesThisWeekByUser,
            Map<UUID, Integer> weekendCheckinsByUser,
            Map<UUID, Integer> totalCheckinsByUser,
            Map<UUID, HuddleParticipantRepository.UserActivityWindow> windowByUser,
            LocalDateTime weekStart) {

        record Scored(User user, int streak, int huddlesThisWeek,
                      int weekendCheckins, int totalCheckins,
                      LocalDateTime firstJoin, LocalDateTime lastBefore) {}

        List<Scored> active = new ArrayList<>();
        for (CircleMember m : members) {
            User u = m.getUser();
            int streak = u.getStreakCount() == null ? 0 : u.getStreakCount();
            int huddles = huddlesThisWeekByUser.getOrDefault(u.getId(), 0);
            if (streak <= 0 && huddles <= 0) continue; // hide inactive

            HuddleParticipantRepository.UserActivityWindow w = windowByUser.get(u.getId());
            active.add(new Scored(
                    u,
                    streak,
                    huddles,
                    weekendCheckinsByUser.getOrDefault(u.getId(), 0),
                    totalCheckinsByUser.getOrDefault(u.getId(), 0),
                    w == null ? null : w.getFirstJoin(),
                    w == null ? null : w.getLastBefore()));
        }

        active.sort(Comparator
                .comparingInt((Scored s) -> s.streak).reversed()
                .thenComparing(Comparator.comparingInt((Scored s) -> s.huddlesThisWeek).reversed())
                .thenComparing(s -> {
                    UserProfile p = s.user.getProfile();
                    return p == null || p.getAlias() == null ? "" : p.getAlias();
                }));

        List<LeaderboardResponse.CrewRow> out = new ArrayList<>(Math.min(active.size(), LANE_LIMIT));
        int rank = 1;
        for (Scored s : active) {
            if (rank > LANE_LIMIT) break;
            CrewLabel label = assignLabel(
                    s.streak, s.huddlesThisWeek, s.weekendCheckins, s.totalCheckins,
                    s.firstJoin, s.lastBefore, weekStart);
            UserProfile profile = s.user.getProfile();
            out.add(LeaderboardResponse.CrewRow.builder()
                    .rank(rank++)
                    .userId(s.user.getId())
                    .alias(profile != null ? profile.getAlias() : null)
                    .avatarUrl(profile != null ? profile.getAvatarUrlAlias() : null)
                    .streakDays(s.streak)
                    .huddlesThisWeek(s.huddlesThisWeek)
                    .label(label.name())
                    .labelEmoji(label.emoji)
                    .labelText(label.text)
                    .build());
        }
        return out;
    }

    /**
     * Priority-resolved label assignment. First matching rule wins.
     * Order: On Fire → Community Regular → Welcome Back → New Face →
     * Weekend Warrior → Consistent → Showed Up (fallback).
     */
    static CrewLabel assignLabel(int streak, int huddlesThisWeek,
                                  int weekendCheckins, int totalCheckins,
                                  LocalDateTime firstJoin, LocalDateTime lastBefore,
                                  LocalDateTime weekStart) {
        if (streak >= 7) return CrewLabel.ON_FIRE;
        if (huddlesThisWeek >= 4) return CrewLabel.COMMUNITY_REGULAR;
        if (huddlesThisWeek >= 1 && lastBefore != null
                && lastBefore.isBefore(weekStart.minusDays(WELCOME_BACK_GAP_DAYS))) {
            return CrewLabel.WELCOME_BACK;
        }
        if (firstJoin != null
                && firstJoin.isAfter(weekStart.minusDays(NEW_FACE_WINDOW_DAYS))) {
            return CrewLabel.NEW_FACE;
        }
        if (huddlesThisWeek >= 2 && totalCheckins > 0 && weekendCheckins == totalCheckins) {
            return CrewLabel.WEEKEND_WARRIOR;
        }
        if (streak >= 2) return CrewLabel.CONSISTENT;
        return CrewLabel.SHOWED_UP;
    }

    /** Crew identity labels — emoji + display text live with the rule. */
    enum CrewLabel {
        ON_FIRE("🔥", "On Fire"),
        COMMUNITY_REGULAR("💪", "Community Regular"),
        WELCOME_BACK("👋", "Welcome Back"),
        NEW_FACE("🌱", "New Face"),
        WEEKEND_WARRIOR("🏃", "Weekend Warrior"),
        CONSISTENT("⚡", "Consistent"),
        SHOWED_UP("✨", "Showed Up");

        final String emoji;
        final String text;
        CrewLabel(String emoji, String text) { this.emoji = emoji; this.text = text; }
    }
}
