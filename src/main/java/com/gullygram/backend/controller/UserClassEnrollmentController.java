package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.UserBookingDto;
import com.gullygram.backend.dto.response.UpcomingClassDto;
import com.gullygram.backend.entity.ClassEnrollment;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.UserEnrollmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class UserClassEnrollmentController {

    private final UserEnrollmentService enrollmentService;
    private final CurrentUser currentUser;

    @PostMapping("/api/user/classes/{classId}/enroll")
    public ResponseEntity<ApiResponse<ClassEnrollment>> enrollInClass(
            @PathVariable UUID classId) {
        ClassEnrollment enrollment = enrollmentService.enrollInClass(currentUser.getUserId(), classId);
        return ResponseEntity.ok(ApiResponse.success("Enrolled in class", enrollment));
    }

    @DeleteMapping("/api/user/classes/{enrollmentId}/cancel")
    public ResponseEntity<ApiResponse<String>> cancelEnrollment(
            @PathVariable UUID enrollmentId) {
        enrollmentService.cancelEnrollment(currentUser.getUserId(), enrollmentId);
        return ResponseEntity.ok(ApiResponse.success("Enrollment cancelled"));
    }

    @GetMapping("/api/user/classes/my-bookings")
    public ResponseEntity<ApiResponse<List<UserBookingDto>>> getMyBookings() {
        List<UserBookingDto> bookings = enrollmentService.getUserBookings(currentUser.getUserId());
        return ResponseEntity.ok(ApiResponse.success(bookings));
    }

    @GetMapping("/api/user/classes/upcoming-classes")
    public ResponseEntity<ApiResponse<List<UserBookingDto>>> getUpcomingClasses() {
        List<UserBookingDto> upcomingClasses = enrollmentService.getUpcomingClasses(currentUser.getUserId());
        return ResponseEntity.ok(ApiResponse.success(upcomingClasses));
    }

    @GetMapping("/api/user/societies/{societyId}/sports/{sportId}/upcoming-classes")
    public ResponseEntity<ApiResponse<List<UpcomingClassDto>>> getSportUpcomingClasses(
            @PathVariable UUID societyId,
            @PathVariable UUID sportId,
            @RequestParam(defaultValue = "7") int daysAhead) {
        List<UpcomingClassDto> classes = enrollmentService.getSportUpcomingClasses(societyId, sportId, daysAhead);
        return ResponseEntity.ok(ApiResponse.success(classes));
    }
}
