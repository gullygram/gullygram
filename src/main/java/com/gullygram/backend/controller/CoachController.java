package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Coach dashboard endpoints. Route-gated to COACH/ADMIN in SecurityConfig.
 * Skeleton for now — real coach features land in a later phase.
 */
@RestController
@RequestMapping("/api/coach")
@RequiredArgsConstructor
public class CoachController {

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> overview() {
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "studentsCount", 0,
            "sessionsToday", 0
        )));
    }
}
