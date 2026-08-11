package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.CreateSeriesRequest;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.HuddleSeries;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.HuddleSeriesRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.util.GeoUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Recurring sessions. {@link #createSeries} stores the schedule and immediately
 * materialises the first window so sessions appear right away; the nightly
 * {@code HuddleSeriesGeneratorScheduler} keeps a rolling window topped up.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HuddleSeriesService {

    /** How far ahead to materialise concrete huddles from a series. */
    public static final int WINDOW_DAYS = 14;

    private final HuddleSeriesRepository seriesRepository;
    private final HuddleRepository huddleRepository;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final UserRepository userRepository;
    private final com.gullygram.backend.repository.RouteRepository routeRepository;
    private final com.gullygram.backend.repository.FacilityRepository facilityRepository;
    private final FacilityService facilityService;

    @Transactional
    public SeriesResult createSeries(UUID userId, CreateSeriesRequest req) {
        User creator = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Circle circle = circleRepository.findById(req.getCircleId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Batch not found"));

        // Only the batch OWNER or an ADMIN coach may schedule sessions.
        CircleMember m = circleMemberRepository.findByCircleIdAndUserId(circle.getId(), userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member of this batch"));
        if (m.getRole() != CircleMember.CircleRole.OWNER && m.getRole() != CircleMember.CircleRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the coach can schedule sessions");
        }

        User host = null;
        if (req.getHostUserId() != null) {
            host = userRepository.findById(req.getHostUserId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Host not found"));
            if (!circleMemberRepository.existsByCircleIdAndUserId(circle.getId(), host.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Host must be a member of the batch");
            }
        }

        com.gullygram.backend.entity.Route route = null;
        if (req.getRouteId() != null) {
            route = routeRepository.findById(req.getRouteId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Route not found"));
        }

        com.gullygram.backend.entity.Facility facility = null;
        if (req.getFacilityId() != null) {
            facility = facilityRepository.findById(req.getFacilityId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
        }

        HuddleSeries series = HuddleSeries.builder()
                .circle(circle)
                .creator(creator)
                .host(host)
                .route(route)
                .facility(facility)
                .title(req.getTitle())
                .description(req.getDescription())
                .lat(req.getLat())
                .lon(req.getLon())
                .geohash(GeoUtil.generateGeohash(req.getLat(), req.getLon()))
                .locationName(req.getLocationName())
                .startTimeLocal(req.getStartTimeLocal())
                .durationMinutes(req.getDurationMinutes() != null ? req.getDurationMinutes() : 60)
                .daysOfWeek(req.getDaysOfWeek())
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .maxParticipants(req.getMaxParticipants() != null ? req.getMaxParticipants() : 30)
                .genderFilter(req.getGenderFilter() != null ? req.getGenderFilter() : Huddle.GenderFilter.EVERYONE)
                .entryFee(req.getEntryFee() != null ? req.getEntryFee() : BigDecimal.ZERO)
                .active(true)
                .build();
        series = seriesRepository.save(series);

        int generated = materialize(series, WINDOW_DAYS);
        return new SeriesResult(series.getId(), generated);
    }

    @Transactional
    public void pauseSeries(UUID userId, UUID seriesId) {
        HuddleSeries series = seriesRepository.findById(seriesId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Series not found"));
        CircleMember m = circleMemberRepository.findByCircleIdAndUserId(series.getCircle().getId(), userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member of this batch"));
        if (m.getRole() != CircleMember.CircleRole.OWNER && m.getRole() != CircleMember.CircleRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the coach can pause sessions");
        }
        series.setActive(false);
        seriesRepository.save(series);
    }

    /**
     * Create concrete huddles for every matching date in the next
     * {@code windowDays} that isn't already generated and isn't in the past.
     * Idempotent — safe to run repeatedly. Returns the number created.
     */
    @Transactional
    public int materialize(HuddleSeries series, int windowDays) {
        if (!series.isActive()) return 0;
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        LocalTime timeOfDay = LocalTime.parse(series.getStartTimeLocal());
        int created = 0;

        for (int d = 0; d <= windowDays; d++) {
            LocalDate date = today.plusDays(d);
            if (date.isBefore(series.getStartDate())) continue;
            if (series.getEndDate() != null && date.isAfter(series.getEndDate())) continue;

            int dowIdx = date.getDayOfWeek().getValue() - 1; // Mon=0 .. Sun=6
            if (series.getDaysOfWeek().charAt(dowIdx) != '1') continue;

            LocalDateTime start = date.atTime(timeOfDay);
            if (start.isBefore(now)) continue; // never backfill past sessions

            LocalDateTime dayStart = date.atStartOfDay();
            LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();
            if (huddleRepository.existsBySeriesIdAndStartTimeBetween(series.getId(), dayStart, dayEnd)) continue;

            LocalDateTime end = start.plusMinutes(series.getDurationMinutes());
            // If a facility is attached, skip any date whose slot is already taken.
            if (series.getFacility() != null
                    && !facilityService.isSlotFree(series.getFacility().getId(), start, end)) {
                continue;
            }

            Huddle huddle = Huddle.builder()
                    .creator(series.getCreator())
                    .circle(series.getCircle())
                    .host(series.getHost())
                    .route(series.getRoute())
                    .facility(series.getFacility())
                    .seriesId(series.getId())
                    .title(series.getTitle())
                    .description(series.getDescription())
                    .lat(series.getLat())
                    .lon(series.getLon())
                    .geohash(series.getGeohash())
                    .locationName(series.getLocationName())
                    .startTime(start)
                    .endTime(start.plusMinutes(series.getDurationMinutes()))
                    .maxParticipants(series.getMaxParticipants())
                    .genderFilter(series.getGenderFilter())
                    .entryFee(series.getEntryFee())
                    .status(Huddle.HuddleStatus.OPEN)
                    .build();
            huddle = huddleRepository.save(huddle);
            if (series.getFacility() != null) {
                facilityService.reserveForHuddle(series.getFacility(), huddle);
            }
            created++;
        }
        if (created > 0) {
            log.info("HuddleSeries {} materialised {} session(s)", series.getId(), created);
        }
        return created;
    }

    /** Result of creating a series: its id and how many sessions were generated up front. */
    public record SeriesResult(UUID seriesId, int generatedSessions) {}
}
