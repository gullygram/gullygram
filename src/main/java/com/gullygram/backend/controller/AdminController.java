package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.AdminUserResponse;
import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/** Admin user management. Route-gated to ADMIN in SecurityConfig. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final com.gullygram.backend.service.SocietyAdminService societyAdminService;
    private final com.gullygram.backend.service.CoachAdminService coachAdminService;
    private final com.gullygram.backend.service.AdminMemberLookupService memberLookupService;
    private final CurrentUser currentUser;

    /** Dashboard stat cards: active society + coach counts. */
    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> overview() {
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "totalSocieties", societyAdminService.countActive(),
            "totalCoaches", coachAdminService.countAll(),
            "pendingRequests", societyAdminService.countPendingRequests()
        )));
    }

    /**
     * @param managed true for login-less child profiles only, false for real
     *                accounts only, omitted for both.
     */
    @GetMapping("/users")
    public ResponseEntity<ApiResponse<Page<AdminUserResponse>>> listUsers(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Boolean managed,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
            adminService.listUsers(role, managed, page, size)));
    }

    /** Everything about one person across society sports — balances, attendance, level. */
    @GetMapping("/users/{id}/society-progress")
    public ResponseEntity<ApiResponse<com.gullygram.backend.service.AdminMemberLookupService.PersonView>>
            societyProgress(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(memberLookupService.forUser(id)));
    }

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<ApiResponse<AdminUserResponse>> changeRole(
            @PathVariable UUID id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.success("Role updated",
            adminService.changeRole(currentUser.getUserId(), id, body.get("role"))));
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<ApiResponse<AdminUserResponse>> changeStatus(
            @PathVariable UUID id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.success("Status updated",
            adminService.changeStatus(currentUser.getUserId(), id, body.get("status"))));
    }
}
