package com.gullygram.backend.repository;

import com.gullygram.backend.entity.UserClassBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserClassBookingRepository extends JpaRepository<UserClassBooking, UUID> {

    Optional<UserClassBooking> findByUserIdAndSessionId(UUID userId, UUID sessionId);

    List<UserClassBooking> findByUserId(UUID userId);

    List<UserClassBooking> findBySessionId(UUID sessionId);

    List<UserClassBooking> findByUserIdAndBookingStatus(UUID userId, String bookingStatus);

    @Query("""
        SELECT b FROM UserClassBooking b
        WHERE b.user.id = :userId AND b.bookingStatus = 'CONFIRMED'
        """)
    List<UserClassBooking> findConfirmedBookingsByUser(@Param("userId") UUID userId);

    @Query("""
        SELECT b FROM UserClassBooking b
        WHERE b.session.id = :sessionId AND b.bookingStatus = 'CONFIRMED'
        """)
    List<UserClassBooking> findConfirmedBookingsBySession(@Param("sessionId") UUID sessionId);

    @Query("""
        SELECT b FROM UserClassBooking b
        WHERE b.user.id = :userId AND b.checkedIn = true
        """)
    List<UserClassBooking> findCheckedInBookingsByUser(@Param("userId") UUID userId);

    long countBySessionIdAndBookingStatus(UUID sessionId, String bookingStatus);

    long countBySessionIdAndCheckedInTrue(UUID sessionId);
}
