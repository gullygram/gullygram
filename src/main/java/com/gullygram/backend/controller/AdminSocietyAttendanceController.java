package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.CreateClassPayload;
import com.gullygram.backend.dto.request.GrantSessionsPayload;
import com.gullygram.backend.dto.request.PromoteStagePayload;
import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.ClassResponse;
import com.gullygram.backend.entity.SocietyClass;
import com.gullygram.backend.security.CurrentUser;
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
 * Admin mirror of the coach's attendance flow, plus session grants.
 *
 * <p>Full capability by design: a society whose coach doesn't use the app still
 * needs someone able to record a class. These routes call the same service
 * methods as {@link CoachController}, so the marking rules cannot drift between
 * the two surfaces — they differ only in who is allowed to call them.
 *
 * <p>Route-gated to ADMIN via the {@code /api/admin/**} prefix. Sport and member
 * ownership are still checked against the {@code societyId} in the path.
 */
@RestController
@RequestMapping("/api/admin/societies/{societyId}")
@RequiredArgsConstructor
public class AdminSocietyAttendanceController {

    private final SocietyAttendanceService attendance;
    private final SocietyProgressService progress;
    private final CurrentUser currentUser;

    @GetMapping("/sports/{sportId}/roster")
    public ResponseEntity<ApiResponse<List<SocietyAttendanceService.RosterRow>>> roster(
            @PathVariable UUID societyId, @PathVariable UUID sportId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        attendance.requireSportInSociety(societyId, sportId);
        return ResponseEntity.ok(ApiResponse.success(
            attendance.roster(sportId, date != null ? date : LocalDate.now())));
    }

    @PostMapping("/sports/{sportId}/members/{userId}/present")
    public ResponseEntity<ApiResponse<SocietyAttendanceService.MarkResult>> markPresent(
            @PathVariable UUID societyId, @PathVariable UUID sportId, @PathVariable UUID userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        attendance.requireSportInSociety(societyId, sportId);
        return ResponseEntity.ok(ApiResponse.success("Marked present", attendance.markPresent(
            sportId, userId, date != null ? date : LocalDate.now(), currentUser.getUserId())));
    }

    @DeleteMapping("/sports/{sportId}/members/{userId}/present")
    public ResponseEntity<ApiResponse<SocietyAttendanceService.MarkResult>> voidMark(
            @PathVariable UUID societyId, @PathVariable UUID sportId, @PathVariable UUID userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        attendance.requireSportInSociety(societyId, sportId);
        return ResponseEntity.ok(ApiResponse.success("Attendance undone", attendance.voidMark(
            sportId, userId, date != null ? date : LocalDate.now(), currentUser.getUserId())));
    }

    @GetMapping("/sports/{sportId}/members/{userId}/attendance")
    public ResponseEntity<ApiResponse<List<SocietyAttendanceService.AttendanceRow>>> history(
            @PathVariable UUID societyId, @PathVariable UUID sportId, @PathVariable UUID userId) {
        attendance.requireSportInSociety(societyId, sportId);
        return ResponseEntity.ok(ApiResponse.success(attendance.history(sportId, userId)));
    }

    @PutMapping("/sports/{sportId}/members/{userId}/stage")
    public ResponseEntity<ApiResponse<SocietyProgressService.ProgressView>> promote(
            @PathVariable UUID societyId, @PathVariable UUID sportId, @PathVariable UUID userId,
            @Valid @RequestBody PromoteStagePayload payload) {
        attendance.requireSportInSociety(societyId, sportId);
        return ResponseEntity.ok(ApiResponse.success("Level updated", progress.promote(
            sportId, userId, payload.getStage(), payload.getNote(), currentUser.getUserId())));
    }

    @GetMapping("/sports/{sportId}/ladder")
    public ResponseEntity<ApiResponse<List<String>>> ladder(
            @PathVariable UUID societyId, @PathVariable UUID sportId) {
        attendance.requireSportInSociety(societyId, sportId);
        return ResponseEntity.ok(ApiResponse.success(progress.ladder(sportId)));
    }

    // ── class management ──

    @GetMapping("/sports/{sportId}/classes")
    public ResponseEntity<ApiResponse<List<ClassResponse>>> listClasses(
            @PathVariable UUID societyId, @PathVariable UUID sportId) {
        attendance.requireSportInSociety(societyId, sportId);
        List<SocietyClass> classes = attendance.getClassesForSport(sportId);
        List<ClassResponse> response = classes.stream()
            .map(c -> ClassResponse.builder()
                .id(c.getId())
                .societyId(c.getSociety().getId())
                .sportId(c.getSocietySport().getId())
                .name(c.getName())
                .dayOfWeek(c.getDayOfWeek())
                .startTime(c.getStartTime())
                .endTime(c.getEndTime())
                .maxStudents(c.getMaxStudents())
                .coachId(c.getCoach() != null ? c.getCoach().getId() : null)
                .coachName(c.getCoach() != null && c.getCoach().getProfile() != null
                    ? c.getCoach().getProfile().getRealName() : null)
                .enrollmentCount(attendance.getClassEnrollmentCount(c.getId()))
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build())
            .toList();
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/sports/{sportId}/classes")
    public ResponseEntity<ApiResponse<ClassResponse>> createClass(
            @PathVariable UUID societyId, @PathVariable UUID sportId,
            @Valid @RequestBody CreateClassPayload payload) {
        SocietyClass created = attendance.createClass(societyId, sportId, payload.getName(),
            payload.getDayOfWeek(), payload.getStartTime(), payload.getEndTime(),
            payload.getMaxStudents(), payload.getCoachId());
        ClassResponse response = ClassResponse.builder()
            .id(created.getId())
            .societyId(created.getSociety().getId())
            .sportId(created.getSocietySport().getId())
            .name(created.getName())
            .dayOfWeek(created.getDayOfWeek())
            .startTime(created.getStartTime())
            .endTime(created.getEndTime())
            .maxStudents(created.getMaxStudents())
            .coachId(created.getCoach() != null ? created.getCoach().getId() : null)
            .coachName(created.getCoach() != null && created.getCoach().getProfile() != null
                ? created.getCoach().getProfile().getRealName() : null)
            .enrollmentCount(attendance.getClassEnrollmentCount(created.getId()))
            .createdAt(created.getCreatedAt())
            .updatedAt(created.getUpdatedAt())
            .build();
        return ResponseEntity.ok(ApiResponse.success("Class created", response));
    }

    @PutMapping("/sports/{sportId}/classes/{classId}")
    public ResponseEntity<ApiResponse<ClassResponse>> updateClass(
            @PathVariable UUID societyId, @PathVariable UUID sportId, @PathVariable UUID classId,
            @Valid @RequestBody CreateClassPayload payload) {
        SocietyClass updated = attendance.updateClass(societyId, sportId, classId, payload.getName(),
            payload.getDayOfWeek(), payload.getStartTime(), payload.getEndTime(),
            payload.getMaxStudents(), payload.getCoachId());
        ClassResponse response = ClassResponse.builder()
            .id(updated.getId())
            .societyId(updated.getSociety().getId())
            .sportId(updated.getSocietySport().getId())
            .name(updated.getName())
            .dayOfWeek(updated.getDayOfWeek())
            .startTime(updated.getStartTime())
            .endTime(updated.getEndTime())
            .maxStudents(updated.getMaxStudents())
            .coachId(updated.getCoach() != null ? updated.getCoach().getId() : null)
            .coachName(updated.getCoach() != null && updated.getCoach().getProfile() != null
                ? updated.getCoach().getProfile().getRealName() : null)
            .enrollmentCount(attendance.getClassEnrollmentCount(updated.getId()))
            .createdAt(updated.getCreatedAt())
            .updatedAt(updated.getUpdatedAt())
            .build();
        return ResponseEntity.ok(ApiResponse.success("Class updated", response));
    }

    @DeleteMapping("/sports/{sportId}/classes/{classId}")
    public ResponseEntity<ApiResponse<String>> deleteClass(
            @PathVariable UUID societyId, @PathVariable UUID sportId, @PathVariable UUID classId) {
        attendance.deleteClass(societyId, sportId, classId);
        return ResponseEntity.ok(ApiResponse.success("Class deleted", ""));
    }

    // ── session grants ──

    @PostMapping("/members/{memberId}/grants")
    public ResponseEntity<ApiResponse<Integer>> grant(
            @PathVariable UUID societyId, @PathVariable UUID memberId,
            @Valid @RequestBody GrantSessionsPayload payload) {
        attendance.requireMemberInSociety(societyId, memberId);
        int remaining = attendance.grantSessions(
            memberId, payload.getSessions(), payload.getNote(), currentUser.getUserId());
        return ResponseEntity.ok(ApiResponse.success("Sessions updated", remaining));
    }

    @GetMapping("/members/{memberId}/grants")
    public ResponseEntity<ApiResponse<List<SocietyAttendanceService.GrantRow>>> grants(
            @PathVariable UUID societyId, @PathVariable UUID memberId) {
        attendance.requireMemberInSociety(societyId, memberId);
        return ResponseEntity.ok(ApiResponse.success(attendance.grantHistory(memberId)));
    }

    @GetMapping("/members/{memberId}/progress-history")
    public ResponseEntity<ApiResponse<List<SocietyProgressService.HistoryEntry>>> progressHistory(
            @PathVariable UUID societyId, @PathVariable UUID memberId) {
        attendance.requireMemberInSociety(societyId, memberId);
        return ResponseEntity.ok(ApiResponse.success(progress.history(memberId)));
    }
}
