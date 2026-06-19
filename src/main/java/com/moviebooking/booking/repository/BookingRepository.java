package com.moviebooking.booking.repository;

import com.moviebooking.booking.model.Booking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<Booking> findByIdAndUserId(Long id, Long userId);
    boolean existsByUserIdAndShowIdAndStatus(Long userId, Long showId, Booking.BookingStatus status);
}
