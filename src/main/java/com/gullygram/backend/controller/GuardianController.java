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
}
