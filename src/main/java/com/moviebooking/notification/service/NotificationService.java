package com.moviebooking.notification.service;

import com.moviebooking.notification.event.BookingCancelledEvent;
import com.moviebooking.notification.event.BookingConfirmedEvent;
import com.moviebooking.notification.event.BookingFailedEvent;
import com.moviebooking.notification.model.Notification;
import com.moviebooking.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {
    private final NotificationRepository notificationRepository;

    @EventListener @Async
    public void onConfirmed(BookingConfirmedEvent event) {
        send("BOOKING_CONFIRMED", event.getBooking().getUser().getEmail(),
            "Your booking #" + event.getBooking().getId() + " is confirmed.");
    }

    @EventListener @Async
    public void onCancelled(BookingCancelledEvent event) {
        send("BOOKING_CANCELLED", event.getBooking().getUser().getEmail(),
            "Your booking #" + event.getBooking().getId() + " has been cancelled.");
    }

    @EventListener @Async
    public void onFailed(BookingFailedEvent event) {
        send("BOOKING_FAILED", event.getBooking().getUser().getEmail(),
            "Payment failed for booking #" + event.getBooking().getId() + ".");
    }

    private void send(String type, String email, String message) {
        log.info("[NOTIFICATION] {} → {}: {}", type, email, message);
        Notification n = new Notification();
        n.setType(type); n.setRecipientEmail(email);
        n.setMessage(message); n.setSentAt(LocalDateTime.now());
        notificationRepository.save(n);
    }
}
