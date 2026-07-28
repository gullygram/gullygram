package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.AddSocietyMemberPayload;
import com.gullygram.backend.dto.request.RejectRequestPayload;
import com.gullygram.backend.dto.request.SocietyMemberSportPayload;
import com.gullygram.backend.dto.request.UpdateSocietyMemberPayload;
import com.gullygram.backend.dto.response.AddSocietyMemberResult;
import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.EnrollmentRequestAdminResponse;
import com.gullygram.backend.dto.response.SocietyMemberResponse;
import com.gullygram.backend.entity.EnrollmentRequest;
import com.gullygram.backend.entity.SocietyMember;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.SocietyEnrollmentAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Admin enrollment queue and society roster. Route-gated to ADMIN in
 * SecurityConfig via the {@code /api/admin/**} prefix. Every route is scoped by
 * {@code societyId}, and the service checks that the target sport belongs to it.
 */
@RestController
@RequestMapping("/api/admin/societies/{societyId}")
@RequiredArgsConstructor
public class AdminSocietyEnrollmentController {

    private final SocietyEnrollmentAdminService service;
    private final CurrentUser currentUser;

    // ── requests ──

    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<List<EnrollmentRequestAdminResponse>>> listRequests(
            @PathVariable UUID societyId,
            @RequestParam(required = false) EnrollmentRequest.Status status) {
        return ResponseEntity.ok(ApiResponse.success(service.listRequests(societyId, status)));
    }

    @PostMapping("/requests/{requestId}/approve")
    public ResponseEntity<ApiResponse<EnrollmentRequestAdminResponse>> approve(
            @PathVariable UUID societyId, @PathVariable UUID requestId) {
        return ResponseEntity.ok(ApiResponse.success("Request approved",
            service.approve(societyId, requestId, currentUser.getUserId())));
    }

    @PostMapping("/requests/{requestId}/reject")
    public ResponseEntity<ApiResponse<EnrollmentRequestAdminResponse>> reject(
            @PathVariable UUID societyId, @PathVariable UUID requestId,
            @Valid @RequestBody RejectRequestPayload payload) {
        return ResponseEntity.ok(ApiResponse.success("Request declined",
            service.reject(societyId, requestId, currentUser.getUserId(), payload.getNote())));
    }

    // ── roster ──

    @GetMapping("/members")
    public ResponseEntity<ApiResponse<List<SocietyMemberResponse>>> listMembers(
            @PathVariable UUID societyId,
            @RequestParam(required = false) UUID sportId,
            @RequestParam(required = false) SocietyMember.Status status,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.success(
            service.listMembers(societyId, sportId, status, search)));
    }

    /** Answers 409 with the matching people when name+age already exist here. */
    @PostMapping("/members")
    public ResponseEntity<ApiResponse<AddSocietyMemberResult>> addMember(
            @PathVariable UUID societyId,
            @Valid @RequestBody AddSocietyMemberPayload payload) {
        return ResponseEntity.ok(ApiResponse.success("Member added",
            service.addMember(societyId, payload, currentUser.getUserId())));
    }

    @PostMapping("/members/{userId}/sports")
    public ResponseEntity<ApiResponse<SocietyMemberResponse>> addExistingToSport(
            @PathVariable UUID societyId, @PathVariable UUID userId,
            @Valid @RequestBody SocietyMemberSportPayload payload) {
        return ResponseEntity.ok(ApiResponse.success("Added to sport",
            service.addExistingToSport(societyId, userId, payload, currentUser.getUserId())));
    }

    @PatchMapping("/members/{memberId}")
    public ResponseEntity<ApiResponse<SocietyMemberResponse>> updateStatus(
            @PathVariable UUID societyId, @PathVariable UUID memberId,
            @Valid @RequestBody UpdateSocietyMemberPayload payload) {
        return ResponseEntity.ok(ApiResponse.success("Member updated",
            service.updateStatus(societyId, memberId, payload.getStatus())));
    }
}
