package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.AddChildRequest;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.GuardianService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class GuardianController {

    private final GuardianService guardianService;
    private final CurrentUser currentUser;

    /** Coach (circle owner/admin) adds a managed child to the batch → returns a link code. */
    @PostMapping("/api/circles/{circleId}/children")
    public ResponseEntity<GuardianService.AddChildResult> addChild(
            @PathVariable UUID circleId, @Valid @RequestBody AddChildRequest request) {
        return ResponseEntity.ok(guardianService.addManagedChild(
                currentUser.getCurrentUserEntity(), circleId, request.getRealName(), request.getContact()));
    }

    /** Parent links to a child using the coach's code. */
    @PostMapping("/api/children/link")
    public ResponseEntity<GuardianService.ChildSummary> link(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(
                guardianService.linkChild(currentUser.getCurrentUserEntity(), body.get("code")));
    }

    /** Parent's "My Kids" roll-up. */
    @GetMapping("/api/me/children")
    public ResponseEntity<List<GuardianService.ChildSummary>> myChildren() {
        return ResponseEntity.ok(guardianService.getMyChildren(currentUser.getCurrentUserEntity()));
    }

    /** Full detail for one kid (parent only): per-batch stage, skill bars, attendance. */
    @GetMapping("/api/me/children/{childId}")
    public ResponseEntity<GuardianService.ChildDetail> childDetail(@PathVariable UUID childId) {
        return ResponseEntity.ok(guardianService.getChildDetail(currentUser.getCurrentUserEntity(), childId));
    }

    /** Managed kids the coach already coaches — to enroll an existing kid into another batch. */
    @GetMapping("/api/me/coached-children")
    public ResponseEntity<List<GuardianService.CoachedChild>> coachedChildren() {
        return ResponseEntity.ok(guardianService.getCoachedChildren(currentUser.getCurrentUserEntity()));
    }

    /** Enroll an existing managed kid into this batch (reuses the one profile — no new code). */
    @PostMapping("/api/circles/{circleId}/children/{childId}/enroll")
    public ResponseEntity<GuardianService.ChildSummary> enrollExisting(
            @PathVariable UUID circleId, @PathVariable UUID childId) {
        return ResponseEntity.ok(guardianService.enrollExistingChild(
                currentUser.getCurrentUserEntity(), circleId, childId));
    }
}
