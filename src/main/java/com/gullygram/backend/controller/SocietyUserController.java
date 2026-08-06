package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.EnrollmentRequestPayload;
import com.gullygram.backend.dto.response.*;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.SocietyUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** USER-facing society browsing + demo/enroll. Authenticated (any role). */
@RestController
@RequestMapping("/api/societies")
@RequiredArgsConstructor
public class SocietyUserController {

    private final SocietyUserService societyUserService;
    private final CurrentUser currentUser;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SocietyResponse>>> list() {
        return ResponseEntity.ok(ApiResponse.success(societyUserService.listSocieties()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SocietyResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(societyUserService.getSociety(id)));
    }

    @GetMapping("/{id}/coaches")
    public ResponseEntity<ApiResponse<List<SocietyCoachResponse>>> coaches(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(societyUserService.getCoaches(id)));
    }

    @GetMapping("/{id}/sports")
    public ResponseEntity<ApiResponse<List<SocietySportResponse>>> sports(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(
            societyUserService.getSports(id, currentUser.getUserId())));
    }

    @GetMapping("/{id}/stats")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> stats(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(java.util.Map.of(
            "activePlayers", societyUserService.activePlayers(currentUser.getUserId(), id)
        )));
    }

    @GetMapping("/{id}/active-players")
    public ResponseEntity<ApiResponse<List<ActivePlayerResponse>>> activePlayersDetail(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(societyUserService.activePlayersDetail(currentUser.getUserId(), id)));
    }

    @GetMapping("/{id}/activity")
    public ResponseEntity<ApiResponse<Page<SocietyActivityResponse>>> activity(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success(societyUserService.getActivity(id, page, size)));
    }

    @GetMapping("/{id}/my-activity")
    public ResponseEntity<ApiResponse<Page<SocietyActivityResponse>>> myActivity(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success(
            societyUserService.getMyActivity(currentUser.getUserId(), id, page, size)));
    }

    @PostMapping("/{id}/requests")
    public ResponseEntity<ApiResponse<SocietySportResponse>> request(
            @PathVariable UUID id, @Valid @RequestBody EnrollmentRequestPayload payload) {
        SocietySportResponse response = societyUserService.createRequest(currentUser.getUserId(), id, payload);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success("Request submitted", response));
    }
}
