package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.FamilyMemberRequest;
import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.FamilyMemberResponse;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.FamilyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Per-user "My Family" CRUD. */
@RestController
@RequestMapping("/api/me/family")
@RequiredArgsConstructor
public class FamilyController {

    private final FamilyService familyService;
    private final CurrentUser currentUser;

    @GetMapping
    public ResponseEntity<ApiResponse<List<FamilyMemberResponse>>> list() {
        return ResponseEntity.ok(ApiResponse.success(familyService.list(currentUser.getUserId())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FamilyMemberResponse>> add(@Valid @RequestBody FamilyMemberRequest request) {
        FamilyMemberResponse response = familyService.add(currentUser.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Member added", response));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<FamilyMemberResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody FamilyMemberRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Member updated",
            familyService.update(currentUser.getUserId(), id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        familyService.delete(currentUser.getUserId(), id);
        return ResponseEntity.ok(ApiResponse.success("Member removed", null));
    }
}
