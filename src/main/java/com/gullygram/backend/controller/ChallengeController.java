package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.CreateChallengeRequest;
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
}
