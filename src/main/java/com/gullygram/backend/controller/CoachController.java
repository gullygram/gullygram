package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.PromoteStagePayload;
import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.entity.SocietySport;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.CoachDashboardService;
import com.gullygram.backend.service.SocietyAttendanceService;
import com.gullygram.backend.service.SocietyProgressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Coach dashboard: the societies and sports they coach, the roster they mark, and
 * the ladder they promote through. Route-gated to COACH/ADMIN in SecurityConfig.
 *
 * <p>Every sport-scoped route calls
 * {@link CoachDashboardService#requireTaggedSport} first, so authorisation is
 * enforced per request rather than by the UI choosing what to show.
 */
@RestController
@RequestMapping("/api/coach")
@RequiredArgsConstructor
public class CoachController {

    private final CoachDashboardService dashboard;
    private final SocietyAttendanceService attendance;
    private final SocietyProgressService progress;
    private final CurrentUser currentUser;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<CoachDashboardService.Overview>> overview() {
        return ResponseEntity.ok(ApiResponse.success(dashboard.overview(currentUser.getUserId())));
    }

    @GetMapping("/societies")
    public ResponseEntity<ApiResponse<List<CoachDashboardService.SocietyGroup>>> societies() {
        return ResponseEntity.ok(ApiResponse.success(dashboard.mySocieties(currentUser.getUserId())));
    }

    @GetMapping("/sports/{sportId}/roster")
    public ResponseEntity<ApiResponse<List<SocietyAttendanceService.RosterRow>>> roster(
            @PathVariable UUID sportId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        dashboard.requireTaggedSport(currentUser.getUserId(), sportId);
        return ResponseEntity.ok(ApiResponse.success(
            attendance.roster(sportId, date != null ? date : LocalDate.now())));
    }

    @GetMapping("/sports/{sportId}/ladder")
    public ResponseEntity<ApiResponse<List<String>>> ladder(@PathVariable UUID sportId) {
        dashboard.requireTaggedSport(currentUser.getUserId(), sportId);
        return ResponseEntity.ok(ApiResponse.success(progress.ladder(sportId)));
    }

    /** Mark present. Idempotent — a second call for the same day consumes nothing extra. */
    @PostMapping("/sports/{sportId}/members/{userId}/present")
    public ResponseEntity<ApiResponse<SocietyAttendanceService.MarkResult>> markPresent(
            @PathVariable UUID sportId, @PathVariable UUID userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        dashboard.requireTaggedSport(currentUser.getUserId(), sportId);
        return ResponseEntity.ok(ApiResponse.success("Marked present", attendance.markPresent(
            sportId, userId, date != null ? date : LocalDate.now(), currentUser.getUserId())));
    }

    /** Undo a mark; the session credit returns because the balance is derived. */
    @DeleteMapping("/sports/{sportId}/members/{userId}/present")
    public ResponseEntity<ApiResponse<SocietyAttendanceService.MarkResult>> voidMark(
            @PathVariable UUID sportId, @PathVariable UUID userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        dashboard.requireTaggedSport(currentUser.getUserId(), sportId);
        return ResponseEntity.ok(ApiResponse.success("Attendance undone", attendance.voidMark(
            sportId, userId, date != null ? date : LocalDate.now(), currentUser.getUserId())));
    }

    @PutMapping("/sports/{sportId}/members/{userId}/stage")
    public ResponseEntity<ApiResponse<SocietyProgressService.ProgressView>> promote(
            @PathVariable UUID sportId, @PathVariable UUID userId,
            @Valid @RequestBody PromoteStagePayload payload) {
        SocietySport sport = dashboard.requireTaggedSport(currentUser.getUserId(), sportId);
        return ResponseEntity.ok(ApiResponse.success("Level updated", progress.promote(
            sport.getId(), userId, payload.getStage(), payload.getNote(), currentUser.getUserId())));
    }

    @GetMapping("/sports/{sportId}/members/{userId}/attendance")
    public ResponseEntity<ApiResponse<List<SocietyAttendanceService.AttendanceRow>>> history(
            @PathVariable UUID sportId, @PathVariable UUID userId) {
        dashboard.requireTaggedSport(currentUser.getUserId(), sportId);
        return ResponseEntity.ok(ApiResponse.success(attendance.history(sportId, userId)));
    }
}
