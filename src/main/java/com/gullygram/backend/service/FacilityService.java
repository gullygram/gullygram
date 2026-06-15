package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.BookSlotRequest;
import com.gullygram.backend.dto.request.CreateFacilityRequest;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.Facility;
import com.gullygram.backend.entity.FacilityBooking;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.FacilityBookingRepository;
import com.gullygram.backend.repository.FacilityRepository;
import com.gullygram.backend.repository.HuddleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Facility (court/pool/turf) library + slot booking with conflict detection.
 * A coaching booking creates a huddle on the facility; a casual booking does not.
 */
@Service
@RequiredArgsConstructor
public class FacilityService {

    private final FacilityRepository facilityRepository;
    private final FacilityBookingRepository bookingRepository;
    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final HuddleRepository huddleRepository;

    @Transactional
    public FacilityResponse createFacility(User caller, UUID circleId, CreateFacilityRequest req) {
        Circle circle = circleRepository.findById(circleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Circle not found"));
        requireOperator(circleId, caller);
        Facility f = facilityRepository.save(Facility.builder()
                .circle(circle).name(req.getName().trim()).type(req.getType())
                .openTime(orDefault(req.getOpenTime(), "06:00"))
                .closeTime(orDefault(req.getCloseTime(), "22:00"))
                .slotMinutes(req.getSlotMinutes() != null ? req.getSlotMinutes() : 60)
                .createdBy(caller).build());
        return toResponse(f);
    }

    @Transactional(readOnly = true)
    public List<FacilityResponse> listFacilities(UUID circleId) {
        return facilityRepository.findByCircleId(circleId).stream().map(this::toResponse).collect(Collectors.toList());
    }

    /** Slot grid for a day: each slot marked free/booked. */
    @Transactional(readOnly = true)
    public AvailabilityResponse getAvailability(UUID facilityId, LocalDate date) {
        Facility f = facilityRepository.findById(facilityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
        LocalTime open = LocalTime.parse(f.getOpenTime());
        LocalTime close = LocalTime.parse(f.getCloseTime());
        int step = f.getSlotMinutes() != null ? f.getSlotMinutes() : 60;

        List<FacilityBooking> booked = bookingRepository.findBookedForDay(
                facilityId, date.atStartOfDay(), date.plusDays(1).atStartOfDay());

        List<Slot> slots = new ArrayList<>();
        LocalDateTime s = date.atTime(open);
        LocalDateTime end = date.atTime(close);
        while (!s.plusMinutes(step).isAfter(end)) {
            LocalDateTime slotEnd = s.plusMinutes(step);
            final LocalDateTime fs = s;
            boolean isBooked = booked.stream().anyMatch(
                    b -> b.getStartTime().isBefore(slotEnd) && b.getEndTime().isAfter(fs));
            slots.add(new Slot(s, slotEnd, isBooked));
            s = slotEnd;
        }
        return new AvailabilityResponse(date.toString(), slots);
    }

    @Transactional
    public BookingResponse bookSlot(User caller, UUID facilityId, BookSlotRequest req) {
        Facility f = facilityRepository.findById(facilityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
        UUID circleId = f.getCircle().getId();
        CircleMember m = requireMember(circleId, caller);
        if (req.getEndTime() == null || !req.getEndTime().isAfter(req.getStartTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End must be after start");
        }
        boolean operator = m.getRole() == CircleMember.CircleRole.OWNER || m.getRole() == CircleMember.CircleRole.ADMIN;
        if (req.isAsSession() && !operator) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the coach can book a session");
        }
        if (bookingRepository.existsOverlap(facilityId, req.getStartTime(), req.getEndTime())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That slot is already booked");
        }

        UUID huddleId = null;
        if (req.isAsSession()) {
            Huddle huddle = huddleRepository.save(Huddle.builder()
                    .creator(caller).circle(f.getCircle()).facility(f)
                    .title(req.getTitle() != null && !req.getTitle().isBlank() ? req.getTitle() : f.getName() + " session")
                    .lat(f.getCircle().getLat() != null ? f.getCircle().getLat() : 0.0)
                    .lon(f.getCircle().getLon() != null ? f.getCircle().getLon() : 0.0)
                    .locationName(f.getName())
                    .startTime(req.getStartTime()).endTime(req.getEndTime())
                    .maxParticipants(30).genderFilter(Huddle.GenderFilter.EVERYONE)
                    .status(Huddle.HuddleStatus.OPEN).build());
            huddleId = huddle.getId();
        }

        FacilityBooking b = bookingRepository.save(FacilityBooking.builder()
                .facility(f).startTime(req.getStartTime()).endTime(req.getEndTime())
                .bookedBy(caller).huddleId(huddleId).status(FacilityBooking.Status.BOOKED).build());
        return toBookingResponse(b);
    }

    @Transactional
    public void cancelBooking(User caller, UUID bookingId) {
        FacilityBooking b = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found"));
        UUID circleId = b.getFacility().getCircle().getId();
        boolean operator = circleMemberRepository.findByCircleIdAndUserId(circleId, caller.getId())
                .map(m -> m.getRole() == CircleMember.CircleRole.OWNER || m.getRole() == CircleMember.CircleRole.ADMIN)
                .orElse(false);
        if (!b.getBookedBy().getId().equals(caller.getId()) && !operator) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the booker or an admin can cancel");
        }
        b.setStatus(FacilityBooking.Status.CANCELLED);
        bookingRepository.save(b);
        if (b.getHuddleId() != null) {
            huddleRepository.findById(b.getHuddleId()).ifPresent(h -> {
                h.softDelete();
                huddleRepository.save(h);
            });
        }
    }

    /** True when no BOOKED reservation overlaps the window on this facility. */
    @Transactional(readOnly = true)
    public boolean isSlotFree(UUID facilityId, LocalDateTime start, LocalDateTime end) {
        return !bookingRepository.existsOverlap(facilityId, start, end);
    }

    /** Reserve a facility for an already-created session huddle. Returns false on conflict (no booking made). */
    @Transactional
    public boolean reserveForHuddle(Facility facility, Huddle huddle) {
        if (bookingRepository.existsOverlap(facility.getId(), huddle.getStartTime(), huddle.getEndTime())) {
            return false;
        }
        bookingRepository.save(FacilityBooking.builder()
                .facility(facility).startTime(huddle.getStartTime()).endTime(huddle.getEndTime())
                .bookedBy(huddle.getCreator()).huddleId(huddle.getId())
                .status(FacilityBooking.Status.BOOKED).build());
        return true;
    }

    // ── gates / mapping ──

    private CircleMember requireMember(UUID circleId, User caller) {
        return circleMemberRepository.findByCircleIdAndUserId(circleId, caller.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Join the circle to book"));
    }

    private void requireOperator(UUID circleId, User caller) {
        CircleMember m = requireMember(circleId, caller);
        if (m.getRole() != CircleMember.CircleRole.OWNER && m.getRole() != CircleMember.CircleRole.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner or an admin can manage facilities");
        }
    }

    private static String orDefault(String v, String d) { return v == null || v.isBlank() ? d : v; }

    private FacilityResponse toResponse(Facility f) {
        return new FacilityResponse(f.getId(), f.getName(), f.getType(),
                f.getOpenTime(), f.getCloseTime(), f.getSlotMinutes());
    }

    private BookingResponse toBookingResponse(FacilityBooking b) {
        return new BookingResponse(b.getId(), b.getFacility().getId(),
                b.getStartTime(), b.getEndTime(), b.getHuddleId(), b.getStatus().name());
    }

    // ── response records ──
    public record FacilityResponse(UUID id, String name, String type, String openTime, String closeTime, Integer slotMinutes) {}
    public record Slot(LocalDateTime start, LocalDateTime end, boolean booked) {}
    public record AvailabilityResponse(String date, List<Slot> slots) {}
    public record BookingResponse(UUID id, UUID facilityId, LocalDateTime startTime, LocalDateTime endTime, UUID huddleId, String status) {}
}
