package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.AttendedClassDto;
import com.gullygram.backend.dto.response.UpcomingClassDto;
import com.gullygram.backend.dto.response.AttendanceSummaryDto;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.UserAttendanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserAttendanceController {

    private final UserAttendanceService userAttendanceService;
    private final CurrentUser currentUser;

    @GetMapping("/societies/{societyId}/sports/{sportId}/attended-classes")
    public ResponseEntity<ApiResponse<List<AttendedClassDto>>> getAttendedClasses(
            @PathVariable UUID societyId, @PathVariable UUID sportId,
            @RequestParam(required = false, defaultValue = "10") int limit) {
        List<AttendedClassDto> attended = userAttendanceService.getAttendedClasses(
            currentUser.getUserId(), sportId, limit);
        return ResponseEntity.ok(ApiResponse.success(attended));
    }

    @GetMapping("/societies/{societyId}/sports/{sportId}/upcoming-classes")
    public ResponseEntity<ApiResponse<List<UpcomingClassDto>>> getUpcomingClasses(
            @PathVariable UUID societyId, @PathVariable UUID sportId,
            @RequestParam(required = false, defaultValue = "7") int daysAhead) {
        List<UpcomingClassDto> upcoming = userAttendanceService.getUpcomingClasses(
            currentUser.getUserId(), sportId, daysAhead);
        return ResponseEntity.ok(ApiResponse.success(upcoming));
    }

    @GetMapping("/societies/{societyId}/sports/{sportId}/attendance-summary")
    public ResponseEntity<ApiResponse<AttendanceSummaryDto>> getAttendanceSummary(
            @PathVariable UUID societyId, @PathVariable UUID sportId) {
        AttendanceSummaryDto summary = userAttendanceService.getAttendanceSummary(
            currentUser.getUserId(), sportId);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }
}
