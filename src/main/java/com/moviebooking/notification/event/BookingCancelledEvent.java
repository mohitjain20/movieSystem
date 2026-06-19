package com.moviebooking.notification.event;

import com.moviebooking.booking.model.Booking;
import lombok.Getter;

@Getter
public class BookingCancelledEvent {
    private final Booking booking;
    public BookingCancelledEvent(Booking booking) { this.booking = booking; }
}
