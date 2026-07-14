package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.AddCoachRequest;
import com.gullygram.backend.dto.request.CreateAcademyRequest;
import com.gullygram.backend.dto.request.CreateCircleRequest;
import com.gullygram.backend.dto.request.CreateProgramRequest;
import com.gullygram.backend.dto.request.UpdateBankDetailsRequest;
import com.gullygram.backend.dto.response.AcademyKpiResponse;
import com.gullygram.backend.dto.response.AcademyResponse;
import com.gullygram.backend.dto.response.CircleResponse;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.AcademyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/academies")
@RequiredArgsConstructor
public class AcademyController {

    private final AcademyService academyService;
    private final CurrentUser currentUser;

    @PostMapping
    public ResponseEntity<AcademyResponse> create(@Valid @RequestBody CreateAcademyRequest request) {
        return ResponseEntity.ok(academyService.createAcademy(currentUser.getCurrentUserEntity(), request));
    }

    @GetMapping("/my")
    public ResponseEntity<List<AcademyResponse>> myAcademies() {
        return ResponseEntity.ok(academyService.getMyAcademies(currentUser.getCurrentUserEntity()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AcademyResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(academyService.getAcademy(id, currentUser.getCurrentUserEntity()));
    }

    /** Owner-only: set payout bank details once so every future paid batch inherits them. */
    @PutMapping("/{id}/bank-details")
    public ResponseEntity<AcademyResponse> updateBankDetails(
            @PathVariable UUID id, @Valid @RequestBody UpdateBankDetailsRequest request) {
        return ResponseEntity.ok(academyService.updateBankDetails(currentUser.getCurrentUserEntity(), id, request));
    }

    // ── Programs ──
    @PostMapping("/{id}/programs")
    public ResponseEntity<AcademyService.ProgramResponse> createProgram(
            @PathVariable UUID id, @Valid @RequestBody CreateProgramRequest request) {
        return ResponseEntity.ok(academyService.createProgram(currentUser.getCurrentUserEntity(), id, request));
    }

    @GetMapping("/{id}/programs")
    public ResponseEntity<List<AcademyService.ProgramResponse>> listPrograms(@PathVariable UUID id) {
        return ResponseEntity.ok(academyService.listPrograms(id));
    }

    // ── Coaches ──
    @PostMapping("/{id}/coaches")
    public ResponseEntity<AcademyService.CoachResponse> addCoach(
            @PathVariable UUID id, @RequestBody AddCoachRequest request) {
        return ResponseEntity.ok(academyService.addCoach(currentUser.getCurrentUserEntity(), id, request));
    }

    @GetMapping("/{id}/coaches")
    public ResponseEntity<List<AcademyService.CoachResponse>> listCoaches(@PathVariable UUID id) {
        return ResponseEntity.ok(academyService.listCoaches(id, currentUser.getCurrentUserEntity()));
    }

    @DeleteMapping("/{id}/coaches/{coachUserId}")
    public ResponseEntity<Void> removeCoach(@PathVariable UUID id, @PathVariable UUID coachUserId) {
        academyService.removeCoach(currentUser.getCurrentUserEntity(), id, coachUserId);
        return ResponseEntity.noContent().build();
    }

    // ── Batches ──
    @PostMapping("/{id}/batches")
    public ResponseEntity<CircleResponse> createBatch(
            @PathVariable UUID id, @Valid @RequestBody CreateCircleRequest request) {
        return ResponseEntity.ok(academyService.createBatch(currentUser.getCurrentUserEntity(), id, request));
    }

    @GetMapping("/{id}/batches")
    public ResponseEntity<List<CircleResponse>> listBatches(@PathVariable UUID id) {
        return ResponseEntity.ok(academyService.listBatches(id, currentUser.getCurrentUserEntity()));
    }

    // ── Roll-ups ──
    @GetMapping("/{id}/kpis")
    public ResponseEntity<AcademyKpiResponse> kpis(@PathVariable UUID id) {
        return ResponseEntity.ok(academyService.getKpis(id, currentUser.getCurrentUserEntity()));
    }

    @GetMapping("/{id}/students")
    public ResponseEntity<List<AcademyService.StudentRow>> students(@PathVariable UUID id) {
        return ResponseEntity.ok(academyService.getStudents(id, currentUser.getCurrentUserEntity()));
    }
}
