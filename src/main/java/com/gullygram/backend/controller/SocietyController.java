package com.gullygram.backend.controller;

import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.SocietyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class SocietyController {

    private final SocietyService societyService;
    private final CurrentUser currentUser;

    /** The "My Society" home — facilities, child + adult classes, today's sessions, role flags. */
    @GetMapping("/api/society/{id}/home")
    public ResponseEntity<SocietyService.SocietyHome> home(@PathVariable UUID id) {
        return ResponseEntity.ok(societyService.getHome(id, currentUser.getCurrentUserEntity()));
    }

    /** Add your society — one call creates the umbrella + community circle. */
    @PostMapping("/api/society")
    public ResponseEntity<SocietyService.SocietyBrief> create(
            @org.springframework.web.bind.annotation.RequestBody @jakarta.validation.Valid com.gullygram.backend.dto.request.CreateSocietyRequest req) {
        return ResponseEntity.ok(societyService.createSociety(currentUser.getCurrentUserEntity(),
                req.getName(), req.getCategory(), req.getLat(), req.getLon(), req.getBannerUrl()));
    }

    /** Societies the current user belongs to (for the landing redirect + switcher). */
    @GetMapping("/api/me/societies")
    public ResponseEntity<List<SocietyService.SocietyBrief>> mySocieties() {
        return ResponseEntity.ok(societyService.getMySocieties(currentUser.getCurrentUserEntity()));
    }

    /** Operator sets the residential society's display name + banner. */
    @PutMapping("/api/society/{id}")
    public ResponseEntity<Void> update(@PathVariable UUID id, @RequestBody java.util.Map<String, String> body) {
        societyService.updateSociety(id, currentUser.getCurrentUserEntity(),
                body.get("societyName"), body.get("societyBannerUrl"));
        return ResponseEntity.noContent().build();
    }

    /** Operator dashboard analytics: attendance %, venue/coach utilization, cancelled/rescheduled. */
    @GetMapping("/api/society/{id}/analytics")
    public ResponseEntity<SocietyService.Analytics> analytics(@PathVariable UUID id) {
        return ResponseEntity.ok(societyService.getAnalytics(id, currentUser.getCurrentUserEntity()));
    }

    /** Operator audit trail of admin actions. */
    @GetMapping("/api/society/{id}/audit")
    public ResponseEntity<List<com.gullygram.backend.service.AuditService.AuditEntry>> audit(@PathVariable UUID id) {
        return ResponseEntity.ok(societyService.getAuditTrail(id, currentUser.getCurrentUserEntity()));
    }
}
