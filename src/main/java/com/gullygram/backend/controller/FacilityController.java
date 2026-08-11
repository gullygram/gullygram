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

    /** Operator blocks a slot for an offline/walk-in booking (online↔offline single source of truth). */
    @PostMapping("/api/facilities/{facilityId}/blocks")
    public ResponseEntity<FacilityService.BookingResponse> block(
            @PathVariable UUID facilityId, @RequestBody java.util.Map<String, String> body) {
        return ResponseEntity.ok(facilityService.blockSlot(currentUser.getCurrentUserEntity(), facilityId,
                java.time.LocalDateTime.parse(body.get("startTime")),
                java.time.LocalDateTime.parse(body.get("endTime")), body.get("note")));
    }

    /** Operator toggles/updates the maintenance window (the weekly maintenance update). */
    @PutMapping("/api/facilities/{facilityId}/maintenance")
    public ResponseEntity<FacilityService.FacilityResponse> maintenance(
            @PathVariable UUID facilityId, @RequestBody java.util.Map<String, String> body) {
        boolean on = Boolean.parseBoolean(body.getOrDefault("underMaintenance", "true"));
        java.time.LocalDateTime until = body.get("until") != null ? java.time.LocalDateTime.parse(body.get("until")) : null;
        return ResponseEntity.ok(facilityService.setMaintenance(currentUser.getCurrentUserEntity(), facilityId, on, body.get("note"), until));
    }

    /** Edit a venue. */
    @PutMapping("/api/facilities/{facilityId}")
    public ResponseEntity<FacilityService.FacilityResponse> update(
            @PathVariable UUID facilityId, @RequestBody CreateFacilityRequest request) {
        return ResponseEntity.ok(facilityService.updateFacility(currentUser.getCurrentUserEntity(), facilityId, request));
    }

    /** Delete a venue (refused if it has upcoming bookings). */
    @DeleteMapping("/api/facilities/{facilityId}")
    public ResponseEntity<Void> deleteFacility(@PathVariable UUID facilityId) {
        facilityService.deleteFacility(currentUser.getCurrentUserEntity(), facilityId);
        return ResponseEntity.noContent().build();
    }

    /** Resident joins the waitlist for a taken slot. */
    @PostMapping("/api/facilities/{facilityId}/waitlist")
    public ResponseEntity<Void> waitlist(
            @PathVariable UUID facilityId, @RequestBody java.util.Map<String, String> body) {
        facilityService.joinWaitlist(currentUser.getCurrentUserEntity(), facilityId,
                java.time.LocalDateTime.parse(body.get("startTime")),
                java.time.LocalDateTime.parse(body.get("endTime")));
        return ResponseEntity.noContent().build();
    }
}
