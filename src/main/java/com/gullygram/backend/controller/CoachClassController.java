package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.ClassResponse;
import com.gullygram.backend.dto.response.ClassRosterResponse;
import com.gullygram.backend.dto.response.AvailableUserResponse;
import com.gullygram.backend.dto.response.CoachProfileResponse;
import com.gullygram.backend.entity.SocietyClass;
import com.gullygram.backend.exception.ResourceNotFoundException;
import com.gullygram.backend.repository.SocietyClassRepository;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.SocietyAttendanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Coach-facing endpoints for class roster management.
 * Coaches can view their class rosters and manage student enrollment.
 */
@RestController
@RequestMapping("/api/coach/classes")
@RequiredArgsConstructor
public class CoachClassController {

    private final SocietyAttendanceService attendance;
    private final CurrentUser currentUser;
    private final SocietyClassRepository classRepository;

    @GetMapping("/{classId}/roster")
    public ResponseEntity<ApiResponse<ClassRosterResponse>> getClassRoster(
            @PathVariable UUID classId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        // Verify coach owns this class
        SocietyClass societyClass = classRepository.findByIdAndDeletedFalse(classId)
            .orElseThrow(() -> new ResourceNotFoundException("Class not found"));
        if (societyClass.getCoach() == null || !societyClass.getCoach().getId().equals(currentUser.getUserId())) {
            throw new ResourceNotFoundException("You are not assigned to this class");
        }

        LocalDate rosterDate = date != null ? date : LocalDate.now();
        ClassRosterResponse roster = attendance.getClassRoster(classId, rosterDate);
        return ResponseEntity.ok(ApiResponse.success(roster));
    }

    @GetMapping("/{classId}/available-users")
    public ResponseEntity<ApiResponse<List<AvailableUserResponse>>> getAvailableUsers(
            @PathVariable UUID classId) {
        // Verify coach owns this class
        SocietyClass societyClass = classRepository.findByIdAndDeletedFalse(classId)
            .orElseThrow(() -> new ResourceNotFoundException("Class not found"));
        if (societyClass.getCoach() == null || !societyClass.getCoach().getId().equals(currentUser.getUserId())) {
            throw new ResourceNotFoundException("You are not assigned to this class");
        }

        List<AvailableUserResponse> users = attendance.getAvailableUsersForClass(classId);
        return ResponseEntity.ok(ApiResponse.success(users));
    }

    @GetMapping("/sport/{sportId}")
    public ResponseEntity<ApiResponse<List<ClassResponse>>> listClassesForSport(
            @PathVariable UUID sportId) {
        List<ClassResponse> classes = attendance.listClassesForSport(sportId);
        return ResponseEntity.ok(ApiResponse.success(classes));
    }

    @GetMapping("/society/{societyId}/sport/{sportId}")
    public ResponseEntity<ApiResponse<List<ClassResponse>>> listClassesForSocietySport(
            @PathVariable UUID societyId,
            @PathVariable UUID sportId) {
        attendance.requireSportInSociety(societyId, sportId);
        List<ClassResponse> classes = attendance.listClassesForSport(sportId);
        // Filter to only show classes assigned to this coach
        UUID coachId = currentUser.getUserId();
        List<ClassResponse> coachClasses = classes.stream()
            .filter(c -> c.getCoachId() != null && c.getCoachId().equals(coachId))
            .toList();
        return ResponseEntity.ok(ApiResponse.success(coachClasses));
    }
}
