package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.UserBookingDto;
import com.gullygram.backend.entity.ClassEnrollment;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.UserEnrollmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/user/classes")
@RequiredArgsConstructor
public class UserClassEnrollmentController {

    private final UserEnrollmentService enrollmentService;
    private final CurrentUser currentUser;

    @PostMapping("/{classId}/enroll")
    public ResponseEntity<ApiResponse<ClassEnrollment>> enrollInClass(
            @PathVariable UUID classId) {
        ClassEnrollment enrollment = enrollmentService.enrollInClass(currentUser.getUserId(), classId);
        return ResponseEntity.ok(ApiResponse.success("Enrolled in class", enrollment));
    }

    @DeleteMapping("/{enrollmentId}/cancel")
    public ResponseEntity<ApiResponse<String>> cancelEnrollment(
            @PathVariable UUID enrollmentId) {
        enrollmentService.cancelEnrollment(currentUser.getUserId(), enrollmentId);
        return ResponseEntity.ok(ApiResponse.success("Enrollment cancelled"));
    }

    @GetMapping("/my-bookings")
    public ResponseEntity<ApiResponse<List<UserBookingDto>>> getMyBookings() {
        List<UserBookingDto> bookings = enrollmentService.getUserBookings(currentUser.getUserId());
        return ResponseEntity.ok(ApiResponse.success(bookings));
    }

    @GetMapping("/upcoming-classes")
    public ResponseEntity<ApiResponse<List<UserBookingDto>>> getUpcomingClasses() {
        List<UserBookingDto> upcomingClasses = enrollmentService.getUpcomingClasses(currentUser.getUserId());
        return ResponseEntity.ok(ApiResponse.success(upcomingClasses));
    }
}
