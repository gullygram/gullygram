package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.CoachRequest;
import com.gullygram.backend.dto.request.CoachSportAssignmentRequest;
import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.CoachResponse;
import com.gullygram.backend.dto.response.CoachAssignmentResponse;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.CoachAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Admin coach CRUD. Route-gated to ADMIN in SecurityConfig. */
@RestController
@RequestMapping("/api/admin/coaches")
@RequiredArgsConstructor
public class AdminCoachController {

    private final CoachAdminService coachAdminService;
    private final CurrentUser currentUser;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<CoachResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success(coachAdminService.list(search, page, size)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CoachResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(coachAdminService.get(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CoachResponse>> create(@Valid @RequestBody CoachRequest request) {
        CoachResponse response = coachAdminService.create(currentUser.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success("Coach created", response));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CoachResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody CoachRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Coach updated", coachAdminService.update(id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deactivate(@PathVariable UUID id) {
        coachAdminService.deactivate(id);
        return ResponseEntity.ok(ApiResponse.success("Coach deactivated", null));
    }

    @PatchMapping("/{id}/activate")
    public ResponseEntity<ApiResponse<CoachResponse>> activate(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success("Coach activated", coachAdminService.activate(id)));
    }

    /**
     * Get all coaches for a society with their sport assignments.
     */
    @GetMapping("/society/{societyId}/assignments")
    public ResponseEntity<ApiResponse<List<CoachAssignmentResponse>>> getCoachAssignmentsBySociety(
            @PathVariable UUID societyId) {
        return ResponseEntity.ok(ApiResponse.success(coachAdminService.getCoachAssignmentsBySociety(societyId)));
    }

    /**
     * Assign sports to a coach in a specific society.
     */
    @PostMapping("/assign-sports")
    public ResponseEntity<ApiResponse<CoachAssignmentResponse>> assignSportsToCoach(
            @Valid @RequestBody CoachSportAssignmentRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Sports assigned",
            coachAdminService.assignSportsToCoach(request)));
    }

    /**
     * Remove all sports assignments for a coach in a society.
     */
    @DeleteMapping("/{coachId}/society/{societyId}/sports")
    public ResponseEntity<ApiResponse<Void>> removeSportAssignments(
            @PathVariable UUID coachId,
            @PathVariable UUID societyId) {
        coachAdminService.removeSportAssignments(coachId, societyId);
        return ResponseEntity.ok(ApiResponse.success("Sport assignments removed", null));
    }
}
