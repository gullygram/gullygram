package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.CreateClassRequest;
import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.dto.response.ClassResponse;
import com.gullygram.backend.entity.SocietyClass;
import com.gullygram.backend.entity.SocietySport;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.SocietyClassRepository;
import com.gullygram.backend.repository.SocietySportRepository;
import com.gullygram.backend.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/admin/societies/{societyId}/sports/{sportId}/classes")
@RequiredArgsConstructor
public class AdminClassController {

    private final SocietyClassRepository societyClassRepository;
    private final SocietySportRepository societySportRepository;
    private final UserRepository userRepository;

    @PostMapping
    @Transactional
    public ResponseEntity<ApiResponse<ClassResponse>> createClass(
            @PathVariable UUID societyId,
            @PathVariable UUID sportId,
            @Valid @RequestBody CreateClassRequest request) {

        SocietySport sport = societySportRepository.findById(sportId)
            .orElseThrow(() -> new RuntimeException("Sport not found"));

        if (!sport.getSociety().getId().equals(societyId)) {
            throw new RuntimeException("Sport does not belong to this society");
        }

        User coach = null;
        if (request.getCoachEmail() != null && !request.getCoachEmail().isEmpty()) {
            coach = userRepository.findByEmail(request.getCoachEmail())
                .orElseThrow(() -> new RuntimeException("Coach not found with email: " + request.getCoachEmail()));
        }

        SocietyClass societyClass = SocietyClass.builder()
            .id(UUID.randomUUID())
            .name(request.getName())
            .dayOfWeek(request.getDayOfWeek())
            .startTime(request.getStartTime())
            .endTime(request.getEndTime())
            .maxStudents(request.getMaxStudents())
            .societySport(sport)
            .coach(coach)
            .deleted(false)
            .build();

        societyClass = societyClassRepository.save(societyClass);

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success("Class created successfully", toClassResponse(societyClass)));
    }

    private ClassResponse toClassResponse(SocietyClass societyClass) {
        String coachName = null;
        if (societyClass.getCoach() != null) {
            if (societyClass.getCoach().getProfile() != null) {
                coachName = societyClass.getCoach().getProfile().getRealName();
            } else {
                coachName = societyClass.getCoach().getEmail();
            }
        }

        return ClassResponse.builder()
            .id(societyClass.getId())
            .name(societyClass.getName())
            .dayOfWeek(societyClass.getDayOfWeek())
            .startTime(societyClass.getStartTime())
            .endTime(societyClass.getEndTime())
            .maxStudents(societyClass.getMaxStudents())
            .coachId(societyClass.getCoach() != null ? societyClass.getCoach().getId() : null)
            .coachName(coachName)
            .coachEmail(societyClass.getCoach() != null ? societyClass.getCoach().getEmail() : null)
            .build();
    }
}
