package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.CreateHuddleRequest;
import com.gullygram.backend.dto.request.CreateSeriesRequest;
import com.gullygram.backend.dto.request.SubmitRunRequest;
import com.gullygram.backend.dto.response.HuddleResponse;
import com.gullygram.backend.dto.response.RunSubmissionResponse;
import com.gullygram.backend.service.HuddleSeriesService;
import com.gullygram.backend.service.HuddleService;
import com.gullygram.backend.service.RunSubmissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.gullygram.backend.dto.response.HuddleParticipantResponse;
import com.gullygram.backend.dto.response.QRResponse;
import com.gullygram.backend.dto.response.CheckInResponse;
import com.gullygram.backend.dto.response.HuddleReportResponse;

import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/huddles")
@RequiredArgsConstructor
public class HuddleController {

    private final HuddleService huddleService;
    private final RunSubmissionService runSubmissionService;
    private final HuddleSeriesService huddleSeriesService;

    @PostMapping("/series")
    public ResponseEntity<HuddleSeriesService.SeriesResult> createSeries(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody CreateSeriesRequest request) {
        return ResponseEntity.ok(huddleSeriesService.createSeries(userId, request));
    }

    @PatchMapping("/series/{seriesId}/pause")
    public ResponseEntity<Void> pauseSeries(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID seriesId) {
        huddleSeriesService.pauseSeries(userId, seriesId);
        return ResponseEntity.ok().build();
    }

    /** Coach roster check-in: mark a managed child present (kids have no QR). */
    @PostMapping("/{huddleId}/roster/{childId}/present")
    public ResponseEntity<CheckInResponse> markChildPresent(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID huddleId,
            @PathVariable UUID childId) {
        return ResponseEntity.ok(huddleService.markChildPresent(userId, huddleId, childId));
    }

    /** Coach flips a member back to absent (e.g. a no-show after Mark all present). */
    @PostMapping("/{huddleId}/roster/{childId}/absent")
    public ResponseEntity<CheckInResponse> markChildAbsent(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID huddleId,
            @PathVariable UUID childId) {
        return ResponseEntity.ok(huddleService.markChildAbsent(userId, huddleId, childId));
    }

    /** Coach marks the whole batch present in one tap. */
    @PostMapping("/{huddleId}/roster/present-all")
    public ResponseEntity<CheckInResponse> markAllPresent(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID huddleId) {
        return ResponseEntity.ok(huddleService.markAllPresent(userId, huddleId));
    }

    /** Coach "Today" hub: every session today across the batches I run. */
    @GetMapping("/me/today")
    public ResponseEntity<List<HuddleService.TodaySession>> todaySessions(
            @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(huddleService.getTodaySessionsForCoach(userId));
    }

    @GetMapping("/{id}/participants")
    public ResponseEntity<List<HuddleParticipantResponse>> getParticipants(@PathVariable UUID id) {
        return ResponseEntity.ok(huddleService.getParticipants(id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<HuddleResponse> getHuddleById(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id) {
        return ResponseEntity.ok(huddleService.getHuddleById(id, userId));
    }

    @PostMapping
    public ResponseEntity<HuddleResponse> createHuddle(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody CreateHuddleRequest request) {
        return ResponseEntity.ok(huddleService.createHuddle(userId, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<HuddleResponse> updateHuddle(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id,
            @Valid @RequestBody com.gullygram.backend.dto.request.UpdateHuddleRequest request) {
        return ResponseEntity.ok(huddleService.updateHuddle(id, userId, request));
    }

    @GetMapping
    public ResponseEntity<List<HuddleResponse>> getNearbyHuddles(
            @AuthenticationPrincipal UUID userId,
            @RequestParam double lat,
            @RequestParam double lon,
            @RequestParam(defaultValue = "10") double radius) {
        return ResponseEntity.ok(huddleService.getNearbyHuddles(userId, lat, lon, radius));
    }

    @PostMapping("/{id}/join")
    public ResponseEntity<Void> joinHuddle(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id) {
        huddleService.joinHuddle(id, userId);
        return ResponseEntity.ok().build();
    }
    
    @PostMapping("/{id}/leave")
    public ResponseEntity<Void> leaveHuddle(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id) {
        huddleService.leaveHuddle(id, userId);
        return ResponseEntity.ok().build();
    }
    @PostMapping("/{id}/complete")
    public ResponseEntity<Void> completeHuddle(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id) {
        huddleService.completeHuddle(id, userId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<Void> cancelHuddle(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id) {
        huddleService.cancelHuddle(id, userId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/report")
    public ResponseEntity<HuddleReportResponse> getHuddleReport(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id) {
        return ResponseEntity.ok(huddleService.getHuddleReport(id, userId));
    }

    @GetMapping("/circle/{circleId}")
    public ResponseEntity<List<HuddleResponse>> getCircleHuddles(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID circleId) {
        return ResponseEntity.ok(huddleService.getCircleHuddles(circleId, userId));
    }

    // ── QR CHECK-IN ──

    @PostMapping("/{id}/qr/generate")
    public ResponseEntity<QRResponse> generateQR(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id,
            @RequestParam(required = false, defaultValue = "false") boolean force) {
        return ResponseEntity.ok(huddleService.generateQR(id, userId, force));
    }

    @GetMapping("/{id}/qr/status")
    public ResponseEntity<QRResponse> getCheckinStatus(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id) {
        return ResponseEntity.ok(huddleService.getCheckinStatus(id, userId));
    }

    @PostMapping("/{id}/checkin")
    public ResponseEntity<CheckInResponse> checkIn(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id,
            @RequestParam String token) {
        return ResponseEntity.ok(huddleService.checkIn(id, userId, token));
    }

    /**
     * Post-run submission. Caller is the participant. Either a Strava
     * activity URL or typed distance+duration is required; see
     * {@link RunSubmissionService} for the full validation rules.
     */
    @PostMapping("/{id}/run")
    public ResponseEntity<RunSubmissionResponse> submitRun(
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id,
            @Valid @RequestBody SubmitRunRequest request) {
        return ResponseEntity.ok(runSubmissionService.submit(id, userId, request));
    }
}
