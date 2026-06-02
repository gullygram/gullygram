package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.CreateChallengeRequest;
import com.gullygram.backend.dto.request.LogRunRequest;
import com.gullygram.backend.dto.response.ChallengeResponse;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.ChallengeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Circle challenges, scoped to a circle. */
@RestController
@RequestMapping("/api/circles/{circleId}/challenges")
@RequiredArgsConstructor
public class ChallengeController {

    private final ChallengeService challengeService;
    private final CurrentUser currentUser;

    @PostMapping
    public ResponseEntity<ChallengeResponse> create(
            @PathVariable UUID circleId, @Valid @RequestBody CreateChallengeRequest request) {
        return ResponseEntity.ok(
                challengeService.createChallenge(currentUser.getCurrentUserEntity(), circleId, request));
    }

    @GetMapping("/active")
    public ResponseEntity<ChallengeResponse> active(@PathVariable UUID circleId) {
        return ResponseEntity.ok(
                challengeService.getActiveChallenge(circleId, currentUser.getCurrentUserEntity()));
    }

    @GetMapping
    public ResponseEntity<List<ChallengeResponse>> list(@PathVariable UUID circleId) {
        return ResponseEntity.ok(
                challengeService.listChallenges(circleId, currentUser.getCurrentUserEntity()));
    }

    @PatchMapping("/{challengeId}/close")
    public ResponseEntity<ChallengeResponse> close(
            @PathVariable UUID circleId, @PathVariable UUID challengeId) {
        return ResponseEntity.ok(
                challengeService.closeChallenge(currentUser.getCurrentUserEntity(), challengeId));
    }

    /** Member self-logs a run toward the challenge (no session/QR needed). */
    @PostMapping("/{challengeId}/log")
    public ResponseEntity<ChallengeResponse> logRun(
            @PathVariable UUID circleId, @PathVariable UUID challengeId,
            @Valid @RequestBody LogRunRequest request) {
        return ResponseEntity.ok(
                challengeService.logRun(currentUser.getCurrentUserEntity(), circleId, challengeId, request));
    }

    /** Owner/admin removes a (usually flagged) run. */
    @DeleteMapping("/{challengeId}/log/{logId}")
    public ResponseEntity<ChallengeResponse> removeRun(
            @PathVariable UUID circleId, @PathVariable UUID challengeId, @PathVariable UUID logId) {
        return ResponseEntity.ok(
                challengeService.removeRun(currentUser.getCurrentUserEntity(), circleId, challengeId, logId));
    }
}
