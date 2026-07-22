package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.SocietyRequest;
import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.SocietyResponse;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.SocietyAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Admin society CRUD. Route-gated to ADMIN in SecurityConfig. */
@RestController
@RequestMapping("/api/admin/societies")
@RequiredArgsConstructor
public class AdminSocietyController {

    private final SocietyAdminService societyAdminService;
    private final CurrentUser currentUser;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<SocietyResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(ApiResponse.success(societyAdminService.list(search, page, size)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SocietyResponse>> get(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(societyAdminService.get(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SocietyResponse>> create(@Valid @RequestBody SocietyRequest request) {
        SocietyResponse response = societyAdminService.create(currentUser.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success("Society created", response));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SocietyResponse>> update(
            @PathVariable UUID id, @Valid @RequestBody SocietyRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Society updated", societyAdminService.update(id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable UUID id) {
        societyAdminService.delete(id);
        return ResponseEntity.ok(ApiResponse.success("Society deleted", null));
    }
}
