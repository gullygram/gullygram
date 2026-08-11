package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.UpdateSkillRequest;
import com.gullygram.backend.dto.response.SkillProfileResponse;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.SkillService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Student skill tracking, scoped to a batch (circle). The coach writes; the
 * batch roll-up reads all profiles for the "My Students" view.
 */
@RestController
@RequestMapping("/api/circles/{circleId}")
@RequiredArgsConstructor
public class SkillController {

    private final SkillService skillService;
    private final CurrentUser currentUser;

    @PutMapping("/students/{studentId}/skills")
    public ResponseEntity<SkillProfileResponse> updateSkills(
            @PathVariable UUID circleId,
            @PathVariable UUID studentId,
            @Valid @RequestBody UpdateSkillRequest request) {
        return ResponseEntity.ok(
                skillService.updateSkills(currentUser.getCurrentUserEntity(), circleId, studentId, request));
    }

    @GetMapping("/students/{studentId}/skills")
    public ResponseEntity<SkillProfileResponse> getProfile(
            @PathVariable UUID circleId, @PathVariable UUID studentId) {
        return ResponseEntity.ok(skillService.getProfile(circleId, studentId));
    }

    @GetMapping("/skills")
    public ResponseEntity<List<SkillProfileResponse>> getCircleProfiles(@PathVariable UUID circleId) {
        return ResponseEntity.ok(skillService.getCircleProfiles(circleId));
    }

    @GetMapping("/students/{studentId}/skills/history")
    public ResponseEntity<List<SkillService.SkillHistoryEntry>> getHistory(
            @PathVariable UUID circleId, @PathVariable UUID studentId) {
        return ResponseEntity.ok(skillService.getHistory(circleId, studentId));
    }
}
