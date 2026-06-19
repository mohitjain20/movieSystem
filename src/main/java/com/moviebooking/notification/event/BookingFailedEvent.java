package com.moviebooking.notification.event;

import com.moviebooking.booking.model.Booking;
import lombok.Getter;

@Getter
public class BookingFailedEvent {
    private final Booking booking;
    public BookingFailedEvent(Booking booking) { this.booking = booking; }
}
