package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.BookSlotRequest;
import com.gullygram.backend.dto.request.CreateFacilityRequest;
import com.gullygram.backend.entity.Circle;
import com.gullygram.backend.entity.CircleMember;
import com.gullygram.backend.entity.Facility;
import com.gullygram.backend.entity.FacilityBooking;
import com.gullygram.backend.entity.Huddle;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.AcademyRepository;
import com.gullygram.backend.repository.CircleMemberRepository;
import com.gullygram.backend.repository.CircleRepository;
import com.gullygram.backend.repository.FacilityBookingRepository;
import com.gullygram.backend.repository.FacilityRepository;
import com.gullygram.backend.repository.HuddleRepository;
import com.gullygram.backend.repository.UserRepository;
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
    private final AcademyRepository academyRepository;
    private final UserRepository userRepository;
    private final com.gullygram.backend.repository.FacilityWaitlistRepository waitlistRepository;
    private final NudgeService nudgeService;
    private final AuditService auditService;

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
        // Pessimistic row-lock so two residents racing for the same slot serialize → no double-book.
        Facility f = facilityRepository.lockById(facilityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
        Circle circle = f.getCircle();
        if (req.getEndTime() == null || !req.getEndTime().isAfter(req.getStartTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End must be after start");
        }
        // A coaching session needs an operator; a casual booking just needs society residency.
        if (req.isAsSession()) {
            CircleMember m = requireMember(circle.getId(), caller);
            if (m.getRole() != CircleMember.CircleRole.OWNER && m.getRole() != CircleMember.CircleRole.ADMIN) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the coach can book a session");
            }
        } else {
            requireSocietyMember(circle, caller);
        }
        if (isUnderMaintenance(f, req.getStartTime())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    f.getMaintenanceNote() != null ? "Under maintenance: " + f.getMaintenanceNote() : "Facility is under maintenance");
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
        // Promote the waitlist: notify the first resident waiting on this freed slot.
        promoteWaitlist(b.getFacility().getId(), b.getStartTime(), b.getEndTime());
    }

    /** True when no BOOKED reservation overlaps the window on this facility. */
    @Transactional(readOnly = true)
    public boolean isSlotFree(UUID facilityId, LocalDateTime start, LocalDateTime end) {
        return !bookingRepository.existsOverlap(facilityId, start, end);
    }

    // ── Venue admin (operator) ──────────────────────────────────────────────

    /** Operator blocks a slot for an offline/walk-in reservation — keeps the grid the single source of truth. */
    @Transactional
    public BookingResponse blockSlot(User caller, UUID facilityId, LocalDateTime start, LocalDateTime end, String note) {
        Facility f = facilityRepository.lockById(facilityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
        requireOperator(f.getCircle().getId(), caller);
        if (end == null || !end.isAfter(start)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End must be after start");
        if (bookingRepository.existsOverlap(facilityId, start, end)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That slot is already booked");
        }
        FacilityBooking b = bookingRepository.save(FacilityBooking.builder()
                .facility(f).startTime(start).endTime(end).bookedBy(caller)
                .status(FacilityBooking.Status.BOOKED).kind("BLOCK").note(note).build());
        audit(f, caller, "FACILITY_BLOCK", b.getId(), "Blocked " + f.getName() + " " + start + (note != null ? " (" + note + ")" : ""));
        return toBookingResponse(b);
    }

    /** Toggle/update a facility's maintenance window (the "weekly maintenance" update). */
    @Transactional
    public FacilityResponse setMaintenance(User caller, UUID facilityId, boolean on, String note, LocalDateTime until) {
        Facility f = facilityRepository.findById(facilityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
        requireOperator(f.getCircle().getId(), caller);
        f.setUnderMaintenance(on);
        f.setMaintenanceNote(on ? note : null);
        f.setMaintenanceUntil(on ? until : null);
        facilityRepository.save(f);
        audit(f, caller, on ? "FACILITY_MAINTENANCE_ON" : "FACILITY_MAINTENANCE_OFF", f.getId(),
                f.getName() + (on ? " under maintenance" + (note != null ? ": " + note : "") : " reopened"));
        return toResponse(f);
    }

    /** Edit a venue's details. */
    @Transactional
    public FacilityResponse updateFacility(User caller, UUID facilityId, CreateFacilityRequest req) {
        Facility f = facilityRepository.findById(facilityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
        requireOperator(f.getCircle().getId(), caller);
        if (req.getName() != null && !req.getName().isBlank()) f.setName(req.getName().trim());
        if (req.getType() != null) f.setType(req.getType());
        if (req.getOpenTime() != null) f.setOpenTime(req.getOpenTime());
        if (req.getCloseTime() != null) f.setCloseTime(req.getCloseTime());
        if (req.getSlotMinutes() != null) f.setSlotMinutes(req.getSlotMinutes());
        facilityRepository.save(f);
        audit(f, caller, "FACILITY_UPDATE", f.getId(), "Edited " + f.getName());
        return toResponse(f);
    }

    /** Delete a venue — refused while it still has upcoming reservations. */
    @Transactional
    public void deleteFacility(User caller, UUID facilityId) {
        Facility f = facilityRepository.findById(facilityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
        requireOperator(f.getCircle().getId(), caller);
        if (bookingRepository.existsByFacilityIdAndStatusAndStartTimeAfter(facilityId, FacilityBooking.Status.BOOKED, LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This venue has upcoming bookings — cancel them before deleting");
        }
        audit(f, caller, "FACILITY_DELETE", facilityId, "Deleted " + f.getName());
        facilityRepository.delete(f);
    }

    // ── Waitlist ────────────────────────────────────────────────────────────

    /** Resident joins the waitlist for a taken slot; gets notified when it frees up. */
    @Transactional
    public void joinWaitlist(User caller, UUID facilityId, LocalDateTime start, LocalDateTime end) {
        Facility f = facilityRepository.findById(facilityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facility not found"));
        requireSocietyMember(f.getCircle(), caller);
        if (!bookingRepository.existsOverlap(facilityId, start, end)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That slot is free — just book it");
        }
        if (waitlistRepository.existsByFacilityIdAndUserIdAndStartTimeAndStatus(facilityId, caller.getId(), start, "WAITING")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You're already on the waitlist for this slot");
        }
        waitlistRepository.save(com.gullygram.backend.entity.FacilityWaitlist.builder()
                .facilityId(facilityId).startTime(start).endTime(end).userId(caller.getId()).status("WAITING").build());
    }

    private void promoteWaitlist(UUID facilityId, LocalDateTime start, LocalDateTime end) {
        try {
            for (com.gullygram.backend.entity.FacilityWaitlist w :
                    waitlistRepository.findByFacilityIdAndStatusOrderByCreatedAtAsc(facilityId, "WAITING")) {
                if (!w.getStartTime().isBefore(end) || !w.getEndTime().isAfter(start)) continue; // not the freed slot
                userRepository.findById(w.getUserId()).ifPresent(u -> nudgeService.notifyMemberOrGuardian(u,
                        com.gullygram.backend.entity.Notification.NotificationType.HUDDLE_UPDATE,
                        "🎾 A slot opened up", "Your waitlisted court slot is now free — book it before it's gone.",
                        "facility", facilityId));
                w.setStatus("NOTIFIED");
                waitlistRepository.save(w);
                break; // notify only the first in line
            }
        } catch (Exception ignored) {}
    }

    // ── helpers ──
    private boolean isUnderMaintenance(Facility f, LocalDateTime when) {
        if (!f.isUnderMaintenance()) return false;
        return f.getMaintenanceUntil() == null || when.isBefore(f.getMaintenanceUntil());
    }

    private void audit(Facility f, User actor, String action, UUID entityId, String detail) {
        UUID academyId = academyRepository.findByHomeCircleId(f.getCircle().getId()).map(a -> a.getId()).orElse(null);
        auditService.log(academyId, actor.getId(), action, "facility", entityId, detail);
    }

    /** Reserve a facility for an already-created session huddle. Returns false on conflict (no booking made). */
    @Transactional
    public boolean reserveForHuddle(Facility facility, Huddle huddle) {
        if (isUnderMaintenance(facility, huddle.getStartTime())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Facility is under maintenance");
        }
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

    /**
     * A society resident may book its facilities — i.e. a member of the venue's circle,
     * OR (when that circle is a society home circle) anyone enrolled in a batch of that
     * society, OR a parent of a managed kid in a batch. Fixes residents being locked out
     * of booking just because their membership is on a class, not the home circle.
     */
    private void requireSocietyMember(Circle facilityCircle, User caller) {
        if (circleMemberRepository.findByCircleIdAndUserId(facilityCircle.getId(), caller.getId()).isPresent()) return;
        var society = academyRepository.findByHomeCircleId(facilityCircle.getId());
        if (society.isPresent()) {
            List<Circle> batches = circleRepository.findByAcademyId(society.get().getId());
            for (Circle b : batches) {
                if (circleMemberRepository.findByCircleIdAndUserId(b.getId(), caller.getId()).isPresent()) return;
            }
            java.util.Set<UUID> myKidIds = new java.util.HashSet<>();
            userRepository.findByManagedById(caller.getId()).forEach(k -> myKidIds.add(k.getId()));
            if (!myKidIds.isEmpty()) {
                for (Circle b : batches) {
                    for (CircleMember cm : circleMemberRepository.findByCircleId(b.getId())) {
                        if (cm.getUser() != null && myKidIds.contains(cm.getUser().getId())) return;
                    }
                }
            }
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Join the society to book its facilities");
    }

    /** Release a class's facility reservation (on reschedule/cancel) so the court frees up. */
    @Transactional
    public void releaseHuddleBooking(UUID huddleId) {
        List<FacilityBooking> bookings = bookingRepository.findByHuddleId(huddleId);
        if (!bookings.isEmpty()) bookingRepository.deleteAll(bookings);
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
                f.getOpenTime(), f.getCloseTime(), f.getSlotMinutes(),
                f.isUnderMaintenance(), f.getMaintenanceNote());
    }

    private BookingResponse toBookingResponse(FacilityBooking b) {
        return new BookingResponse(b.getId(), b.getFacility().getId(),
                b.getStartTime(), b.getEndTime(), b.getHuddleId(), b.getStatus().name());
    }

    // ── response records ──
    public record FacilityResponse(UUID id, String name, String type, String openTime, String closeTime, Integer slotMinutes,
                                   boolean underMaintenance, String maintenanceNote) {}
    public record Slot(LocalDateTime start, LocalDateTime end, boolean booked) {}
    public record AvailabilityResponse(String date, List<Slot> slots) {}
    public record BookingResponse(UUID id, UUID facilityId, LocalDateTime startTime, LocalDateTime endTime, UUID huddleId, String status) {}
}
