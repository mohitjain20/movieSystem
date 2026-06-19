package com.moviebooking.notification.event;

import com.moviebooking.booking.model.Booking;
import lombok.Getter;

@Getter
public class BookingConfirmedEvent {
    private final Booking booking;
    public BookingConfirmedEvent(Booking booking) { this.booking = booking; }
}
