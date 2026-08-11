package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.UserBookingDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Coach-facing endpoints for class management.
 */
@RestController
@RequestMapping("/api/coach/classes")
public class CoachClassController {

    @GetMapping("/my-bookings")
    public ResponseEntity<Map<String, Object>> getMyBookings() {
        return ResponseEntity.ok(Map.of("data", new ArrayList<>()));
    }
}
