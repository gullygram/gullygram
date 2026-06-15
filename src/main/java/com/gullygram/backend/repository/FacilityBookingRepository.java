package com.gullygram.backend.repository;

import com.gullygram.backend.entity.FacilityBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface FacilityBookingRepository extends JpaRepository<FacilityBooking, UUID> {

    /** True if a BOOKED reservation overlaps [start, end) on this facility (existing.start < end AND existing.end > start). */
    @Query("SELECT COUNT(b) > 0 FROM FacilityBooking b WHERE b.facility.id = :facilityId "
            + "AND b.status = com.gullygram.backend.entity.FacilityBooking$Status.BOOKED "
            + "AND b.startTime < :end AND b.endTime > :start")
    boolean existsOverlap(@Param("facilityId") UUID facilityId,
                          @Param("start") LocalDateTime start,
                          @Param("end") LocalDateTime end);

    /** BOOKED reservations starting within a day window (for the availability grid). */
    @Query("SELECT b FROM FacilityBooking b WHERE b.facility.id = :facilityId "
            + "AND b.status = com.gullygram.backend.entity.FacilityBooking$Status.BOOKED "
            + "AND b.startTime >= :from AND b.startTime < :to ORDER BY b.startTime")
    List<FacilityBooking> findBookedForDay(@Param("facilityId") UUID facilityId,
                                           @Param("from") LocalDateTime from,
                                           @Param("to") LocalDateTime to);
}
