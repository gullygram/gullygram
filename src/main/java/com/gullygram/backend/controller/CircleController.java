package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.CircleBroadcastRequest;
import com.gullygram.backend.dto.request.CreateCircleRequest;
import com.gullygram.backend.dto.request.UpdateCirclePriceRequest;
import com.gullygram.backend.dto.response.CircleResponse;
import com.gullygram.backend.dto.response.CircleBroadcastResponse;
import com.gullygram.backend.dto.response.LeaderboardResponse;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.CircleService;
import com.gullygram.backend.service.LeaderboardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/circles")
@RequiredArgsConstructor
public class CircleController {

    private final CircleService circleService;
    private final CurrentUser currentUser;
    private final LeaderboardService leaderboardService;

    @PostMapping
    public ResponseEntity<CircleResponse> createCircle(@Valid @RequestBody CreateCircleRequest request) {
        return ResponseEntity.ok(circleService.createCircle(currentUser.getCurrentUserEntity(), request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CircleResponse> getCircleById(@PathVariable UUID id) {
        // Public endpoint — anonymous viewers see the card without isMember info.
        return currentUser.getCurrentUserEntityOpt()
                .map(user -> ResponseEntity.ok(circleService.getCircleById(id, user)))
                .orElseGet(() -> ResponseEntity.ok(circleService.getCircleById(id)));
    }

    @PostMapping("/{id}/join")
    public ResponseEntity<Void> joinCircle(@PathVariable UUID id) {
        circleService.joinCircle(currentUser.getCurrentUserEntity(), id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/my")
    public ResponseEntity<List<CircleResponse>> getMyCircles() {
        return ResponseEntity.ok(circleService.getMyCircles(currentUser.getCurrentUserEntity()));
    }

    @GetMapping("/nearby")
    public ResponseEntity<List<CircleResponse>> getCirclesNearMe(
            @RequestParam Double lat,
            @RequestParam Double lon,
            @RequestParam(defaultValue = "10") Double radiusKm) {
        return ResponseEntity.ok(circleService.getCirclesNearMe(lat, lon, radiusKm));
    }

    @PostMapping("/{id}/broadcast")
    public ResponseEntity<Map<String, Object>> broadcastToCircle(
            @PathVariable UUID id,
            @Valid @RequestBody CircleBroadcastRequest request) {
        int count = circleService.broadcastToMembers(currentUser.getCurrentUserEntity(), id, request.getContent());
        return ResponseEntity.ok(Map.of(
                "success", true,
                "messagesSent", count
        ));
    }

    @GetMapping("/{id}/broadcasts")
    public ResponseEntity<List<CircleBroadcastResponse>> getCircleBroadcasts(@PathVariable UUID id) {
        return ResponseEntity.ok(circleService.getBroadcastHistory(id));
    }

    @GetMapping("/{id}/members")
    public ResponseEntity<List<CircleService.CircleMemberResponse>> getCircleMembers(@PathVariable UUID id) {
        return ResponseEntity.ok(circleService.getCircleMembers(id));
    }

    /** Coach confirms a UPI/GPay payment received outside Razorpay and activates the member's subscription. */
    @PostMapping("/{id}/members/{userId}/mark-paid")
    public ResponseEntity<Void> markPaid(@PathVariable UUID id, @PathVariable UUID userId) {
        circleService.markPaymentReceived(currentUser.getCurrentUserEntity(), id, userId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/visibility")
    public ResponseEntity<CircleResponse> toggleVisibility(
            @PathVariable UUID id,
            @RequestParam boolean isPublic) {
        return ResponseEntity.ok(circleService.toggleVisibility(currentUser.getCurrentUserEntity(), id, isPublic));
    }

    @PatchMapping("/{id}/price")
    public ResponseEntity<CircleResponse> updatePrice(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCirclePriceRequest request) {
        return ResponseEntity.ok(
                circleService.updatePrice(currentUser.getCurrentUserEntity(), id, request.getPricePerMonth()));
    }

    @PatchMapping("/{id}/members/{userId}/role")
    public ResponseEntity<CircleService.CircleMemberResponse> updateMemberRole(
            @PathVariable UUID id,
            @PathVariable UUID userId,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(
                circleService.updateMemberRole(
                        currentUser.getCurrentUserEntity(), id, userId, body.get("role")));
    }

    @PatchMapping("/{id}/community-invite")
    public ResponseEntity<CircleResponse> setCommunityInviteUrl(
            @PathVariable UUID id,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(
                circleService.setCommunityInviteUrl(
                        currentUser.getCurrentUserEntity(), id, body.get("url")));
    }

    @PostMapping("/{id}/moments")
    public ResponseEntity<CircleService.CircleMomentResponse> addMoment(
            @PathVariable UUID id,
            @RequestBody Map<String, String> body) {
        String imageUrl = body.get("imageUrl");
        String caption = body.getOrDefault("caption", "");
        return ResponseEntity.ok(circleService.addMoment(currentUser.getCurrentUserEntity(), id, imageUrl, caption));
    }

    @GetMapping("/{id}/moments")
    public ResponseEntity<List<CircleService.CircleMomentResponse>> getMoments(@PathVariable UUID id) {
        return ResponseEntity.ok(circleService.getMoments(id));
    }

    /**
     * Weekly leaderboard for the circle — four lanes (distance, pace,
     * attendance, streak) returned together so the client can render tabs
     * without extra roundtrips.
     */
    @GetMapping("/{id}/leaderboard")
    public ResponseEntity<LeaderboardResponse> getLeaderboard(@PathVariable UUID id) {
        return ResponseEntity.ok(leaderboardService.getCircleLeaderboardForCurrentWeek(id));
    }
}
