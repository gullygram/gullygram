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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FacilityServiceTest {

    @Mock private FacilityRepository facilityRepository;
    @Mock private FacilityBookingRepository bookingRepository;
    @Mock private CircleRepository circleRepository;
    @Mock private CircleMemberRepository circleMemberRepository;
    @Mock private HuddleRepository huddleRepository;
    @Mock private com.gullygram.backend.repository.AcademyRepository academyRepository;
    @Mock private com.gullygram.backend.repository.UserRepository userRepository;

    @InjectMocks private FacilityService facilityService;

    private UUID circleId, facilityId;
    private User user;
    private Circle circle;
    private Facility facility;

    @BeforeEach
    void setUp() {
        circleId = UUID.randomUUID();
        facilityId = UUID.randomUUID();
        user = User.builder().id(UUID.randomUUID()).build();
        circle = Circle.builder().id(circleId).name("PSN").lat(12.97).lon(77.59).build();
        facility = Facility.builder().id(facilityId).circle(circle).name("Court 1")
                .openTime("06:00").closeTime("08:00").slotMinutes(60).build();
    }

    private void asMember(CircleMember.CircleRole role) {
        when(circleMemberRepository.findByCircleIdAndUserId(circleId, user.getId()))
                .thenReturn(Optional.of(CircleMember.builder().role(role).build()));
    }

    @Test
    void createFacility_asMember_isForbidden() {
        when(circleRepository.findById(circleId)).thenReturn(Optional.of(circle));
        asMember(CircleMember.CircleRole.MEMBER);
        assertThrows(ResponseStatusException.class,
                () -> facilityService.createFacility(user, circleId, new CreateFacilityRequest()));
    }

    @Test
    void getAvailability_marksBookedSlots() {
        LocalDate date = LocalDate.of(2026, 7, 1);
        when(facilityRepository.findById(facilityId)).thenReturn(Optional.of(facility));
        // 06–08 with 60-min slots → [06–07, 07–08]; one booking 07–08
        when(bookingRepository.findBookedForDay(eq(facilityId), any(), any())).thenReturn(List.of(
                FacilityBooking.builder().startTime(date.atTime(7, 0)).endTime(date.atTime(8, 0)).build()));

        var avail = facilityService.getAvailability(facilityId, date);

        assertEquals(2, avail.slots().size());
        assertFalse(avail.slots().get(0).booked(), "06–07 should be free");
        assertTrue(avail.slots().get(1).booked(), "07–08 should be booked");
    }

    @Test
    void bookSlot_overlap_isRejected() {
        when(facilityRepository.lockById(facilityId)).thenReturn(Optional.of(facility));
        asMember(CircleMember.CircleRole.MEMBER);
        when(bookingRepository.existsOverlap(eq(facilityId), any(), any())).thenReturn(true);

        BookSlotRequest req = new BookSlotRequest();
        req.setStartTime(LocalDateTime.of(2026, 7, 1, 7, 0));
        req.setEndTime(LocalDateTime.of(2026, 7, 1, 8, 0));

        assertThrows(ResponseStatusException.class, () -> facilityService.bookSlot(user, facilityId, req));
    }

    @Test
    void bookSlot_casual_succeeds_withoutHuddle() {
        when(facilityRepository.lockById(facilityId)).thenReturn(Optional.of(facility));
        asMember(CircleMember.CircleRole.MEMBER);
        when(bookingRepository.existsOverlap(eq(facilityId), any(), any())).thenReturn(false);
        when(bookingRepository.save(any(FacilityBooking.class))).thenAnswer(i -> { FacilityBooking b = i.getArgument(0); b.setId(UUID.randomUUID()); return b; });

        BookSlotRequest req = new BookSlotRequest();
        req.setStartTime(LocalDateTime.of(2026, 7, 1, 6, 0));
        req.setEndTime(LocalDateTime.of(2026, 7, 1, 7, 0));

        var res = facilityService.bookSlot(user, facilityId, req);
        assertEquals("BOOKED", res.status());
        assertNull(res.huddleId());
    }

    @Test
    void bookSlot_asSession_byPlainMember_isForbidden() {
        when(facilityRepository.lockById(facilityId)).thenReturn(Optional.of(facility));
        asMember(CircleMember.CircleRole.MEMBER);
        BookSlotRequest req = new BookSlotRequest();
        req.setStartTime(LocalDateTime.of(2026, 7, 1, 6, 0));
        req.setEndTime(LocalDateTime.of(2026, 7, 1, 7, 0));
        req.setAsSession(true);
        assertThrows(ResponseStatusException.class, () -> facilityService.bookSlot(user, facilityId, req));
    }

    @Test
    void bookSlot_underMaintenance_isRejected() {
        Facility maint = Facility.builder().id(facilityId).circle(circle).name("Court 1")
                .openTime("06:00").closeTime("22:00").slotMinutes(60).underMaintenance(true).build();
        when(facilityRepository.lockById(facilityId)).thenReturn(Optional.of(maint));
        asMember(CircleMember.CircleRole.MEMBER);
        BookSlotRequest req = new BookSlotRequest();
        req.setStartTime(LocalDateTime.of(2026, 7, 1, 6, 0));
        req.setEndTime(LocalDateTime.of(2026, 7, 1, 7, 0));
        assertThrows(ResponseStatusException.class, () -> facilityService.bookSlot(user, facilityId, req));
    }

    @Test
    void reserveForHuddle_skipsOnConflict() {
        Huddle h = Huddle.builder().id(UUID.randomUUID()).creator(user)
                .startTime(LocalDateTime.of(2026, 7, 1, 6, 0)).endTime(LocalDateTime.of(2026, 7, 1, 7, 0)).build();
        when(bookingRepository.existsOverlap(eq(facilityId), any(), any())).thenReturn(true);
        assertFalse(facilityService.reserveForHuddle(facility, h));
    }
}
