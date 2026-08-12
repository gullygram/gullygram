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
import java.util.Map;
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
        List<ClassResponse> response = attendance.getClassesForSport(sportId).stream()
            .map(this::toClassResponse)
            .toList();
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/sports/{sportId}/classes")
    public ResponseEntity<ApiResponse<ClassResponse>> createClass(
            @PathVariable UUID societyId, @PathVariable UUID sportId,
            @Valid @RequestBody CreateClassPayload payload) {
        SocietyClass created = attendance.createClass(societyId, sportId, payload);
        return ResponseEntity.ok(ApiResponse.success("Class created", toClassResponse(created)));
    }

    @PutMapping("/sports/{sportId}/classes/{classId}")
    public ResponseEntity<ApiResponse<ClassResponse>> updateClass(
            @PathVariable UUID societyId, @PathVariable UUID sportId, @PathVariable UUID classId,
            @Valid @RequestBody CreateClassPayload payload) {
        SocietyClass updated = attendance.updateClass(societyId, sportId, classId, payload.getName(),
            payload.getDayOfWeek(), payload.getStartTime(), payload.getEndTime(),
            payload.getMaxStudents(), payload.getCoachId());
        return ResponseEntity.ok(ApiResponse.success("Class updated", toClassResponse(updated)));
    }

    @DeleteMapping("/sports/{sportId}/classes/{classId}")
    public ResponseEntity<ApiResponse<String>> deleteClass(
            @PathVariable UUID societyId, @PathVariable UUID sportId, @PathVariable UUID classId) {
        attendance.deleteClass(societyId, sportId, classId);
        return ResponseEntity.ok(ApiResponse.success("Class deleted", ""));
    }

    // ── batch roster: coaches ──

    @GetMapping("/classes/{classId}/coaches")
    public ResponseEntity<ApiResponse<List<ClassResponse.CoachBrief>>> listBatchCoaches(
            @PathVariable UUID societyId, @PathVariable UUID classId) {
        return ResponseEntity.ok(ApiResponse.success(toCoachBriefs(attendance.listClassCoaches(classId))));
    }

    @PostMapping("/classes/{classId}/coaches")
    public ResponseEntity<ApiResponse<List<ClassResponse.CoachBrief>>> addBatchCoach(
            @PathVariable UUID societyId, @PathVariable UUID classId,
            @RequestBody Map<String, String> body) {
        UUID userId = UUID.fromString(body.get("userId"));
        return ResponseEntity.ok(ApiResponse.success("Coach assigned",
            toCoachBriefs(attendance.addClassCoach(classId, userId, body.get("role")))));
    }

    @DeleteMapping("/classes/{classId}/coaches/{userId}")
    public ResponseEntity<ApiResponse<List<ClassResponse.CoachBrief>>> removeBatchCoach(
            @PathVariable UUID societyId, @PathVariable UUID classId, @PathVariable UUID userId) {
        return ResponseEntity.ok(ApiResponse.success("Coach removed",
            toCoachBriefs(attendance.removeClassCoach(classId, userId))));
    }

    // ── batch roster: students ──

    @PostMapping("/classes/{classId}/members")
    public ResponseEntity<ApiResponse<Integer>> addBatchMember(
            @PathVariable UUID societyId, @PathVariable UUID classId,
            @RequestBody Map<String, String> body) {
        attendance.addClassMember(classId, UUID.fromString(body.get("societyMemberId")));
        return ResponseEntity.ok(ApiResponse.success("Student added",
            attendance.listClassMembers(classId).size()));
    }

    @DeleteMapping("/classes/{classId}/members/{societyMemberId}")
    public ResponseEntity<ApiResponse<Integer>> removeBatchMember(
            @PathVariable UUID societyId, @PathVariable UUID classId, @PathVariable UUID societyMemberId) {
        attendance.removeClassMember(classId, societyMemberId);
        return ResponseEntity.ok(ApiResponse.success("Student removed",
            attendance.listClassMembers(classId).size()));
    }

    // ── batch roster: attendance for the batch on a date ──

    @GetMapping("/classes/{classId}/roster")
    public ResponseEntity<ApiResponse<List<SocietyAttendanceService.RosterRow>>> batchRoster(
            @PathVariable UUID societyId, @PathVariable UUID classId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(
            attendance.batchRoster(classId, date != null ? date : LocalDate.now())));
    }

    // ── mappers ──

    private ClassResponse toClassResponse(SocietyClass c) {
        // Coach roster is fetch-joined (OSIV is off), so names survive here; the
        // HEAD coach doubles as the legacy single coachId/coachName.
        List<ClassResponse.CoachBrief> coaches = toCoachBriefs(attendance.listClassCoaches(c.getId()));
        ClassResponse.CoachBrief head = coaches.stream()
            .filter(cb -> "HEAD".equals(cb.getRole())).findFirst()
            .orElse(coaches.isEmpty() ? null : coaches.get(0));

        ClassResponse r = ClassResponse.builder()
            .id(c.getId())
            .societyId(c.getSociety().getId())
            .sportId(c.getSocietySport().getId())
            .name(c.getName())
            .dayOfWeek(c.getDayOfWeek())
            .startTime(c.getStartTime())
            .endTime(c.getEndTime())
            .maxStudents(c.getMaxStudents())
            .coachId(head != null ? head.getUserId() : null)
            .coachName(head != null ? head.getName() : null)
            .enrollmentCount(attendance.getClassEnrollmentCount(c.getId()))
            .createdAt(c.getCreatedAt())
            .updatedAt(c.getUpdatedAt())
            .build();
        if (c.getDaysOfWeek() != null && !c.getDaysOfWeek().isBlank()) {
            r.setDaysOfWeek(List.of(c.getDaysOfWeek().split(",")));
        } else if (c.getDayOfWeek() != null) {
            r.setDaysOfWeek(List.of(c.getDayOfWeek()));
        }
        r.setCoaches(coaches);
        r.setStudentCount(attendance.listClassMembers(c.getId()).size());
        return r;
    }

    private List<ClassResponse.CoachBrief> toCoachBriefs(List<com.gullygram.backend.entity.SocietyClassCoach> coaches) {
        return coaches.stream().map(cc -> {
            var u = cc.getCoach();
            String name = u.getProfile() != null && u.getProfile().getRealName() != null
                ? u.getProfile().getRealName() : u.getEmail();
            return new ClassResponse.CoachBrief(u.getId(), name, cc.getRole().name());
        }).toList();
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
