package com.gullygram.backend.controller;

import com.gullygram.backend.entity.InviteCode;
import com.gullygram.backend.service.InviteCodeService;
import com.gullygram.backend.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.Map;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class InviteController {

    private final InviteCodeService inviteCodeService;
    private final CurrentUser currentUser;

    /** Get (or lazily create) the invite link + stats for the calling user in a circle. */
    @GetMapping("/api/circles/{circleId}/invite")
    public ResponseEntity<InviteCodeService.InviteStats> getInviteStats(
            @PathVariable UUID circleId) {
        return ResponseEntity.ok(inviteCodeService.getStats(currentUser.getCurrentUserEntity(), circleId));
    }

    /**
     * Public redirect endpoint — no auth required.
     * GET /i/{code}  →  302 to app store (or web fallback).
     * The frontend deep-link layer picks up the ?ref= param after install.
     */
    @GetMapping("/i/{code}")
    public ResponseEntity<Void> redirect(@PathVariable String code) {
        inviteCodeService.resolve(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invite link not found"));

        // Send to the Play Store (Android first); iOS / web fallback handled client-side via the
        // universal-link layer. The ref param survives through the install flow so attribution.attribute()
        // is called on first app open / signup.
        String dest = "https://gullygram.net/signup?ref=" + code;
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(dest)).build();
    }

    /**
     * Called by the signup flow to attribute a new install to the referrer.
     * Authenticated — the new user must already have a session token (signup complete).
     */
    @PostMapping("/api/invite/attribute")
    public ResponseEntity<Map<String, String>> attribute(@RequestBody Map<String, String> body) {
        String code = body.get("code");
        if (code == null || code.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "code is required");
        }
        inviteCodeService.attribute(code, currentUser.getCurrentUserEntity());
        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    /**
     * Resolve a code to its circle — used by the post-install deep link so the
     * frontend can drop the new user straight into the right circle.
     */
    @GetMapping("/api/invite/resolve/{code}")
    public ResponseEntity<Map<String, Object>> resolve(@PathVariable String code) {
        InviteCode ic = inviteCodeService.resolve(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invite link not found"));

        return ResponseEntity.ok(Map.of(
                "code", ic.getCode(),
                "circleId", ic.getCircle() != null ? ic.getCircle().getId() : "",
                "circleName", ic.getCircle() != null ? ic.getCircle().getName() : ""
        ));
    }
}
