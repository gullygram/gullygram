package com.gullygram.backend.controller;

import com.gullygram.backend.dto.request.BookSlotRequest;
import com.gullygram.backend.dto.request.CreateFacilityRequest;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.FacilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class FacilityController {

    private final FacilityService facilityService;
    private final CurrentUser currentUser;

    @PostMapping("/api/circles/{circleId}/facilities")
    public ResponseEntity<FacilityService.FacilityResponse> create(
            @PathVariable UUID circleId, @Valid @RequestBody CreateFacilityRequest request) {
        return ResponseEntity.ok(facilityService.createFacility(currentUser.getCurrentUserEntity(), circleId, request));
    }

    @GetMapping("/api/circles/{circleId}/facilities")
    public ResponseEntity<List<FacilityService.FacilityResponse>> list(@PathVariable UUID circleId) {
        return ResponseEntity.ok(facilityService.listFacilities(circleId));
    }

    @GetMapping("/api/facilities/{facilityId}/availability")
    public ResponseEntity<FacilityService.AvailabilityResponse> availability(
            @PathVariable UUID facilityId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(facilityService.getAvailability(facilityId, date));
    }

    @PostMapping("/api/facilities/{facilityId}/bookings")
    public ResponseEntity<FacilityService.BookingResponse> book(
            @PathVariable UUID facilityId, @Valid @RequestBody BookSlotRequest request) {
        return ResponseEntity.ok(facilityService.bookSlot(currentUser.getCurrentUserEntity(), facilityId, request));
    }

    @DeleteMapping("/api/facilities/bookings/{bookingId}")
    public ResponseEntity<Void> cancel(@PathVariable UUID bookingId) {
        facilityService.cancelBooking(currentUser.getCurrentUserEntity(), bookingId);
        return ResponseEntity.ok().build();
    }
}
