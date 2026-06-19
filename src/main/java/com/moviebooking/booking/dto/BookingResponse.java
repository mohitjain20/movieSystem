package com.moviebooking.booking.dto;

import com.moviebooking.booking.model.Booking;
import com.moviebooking.payment.model.Payment;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class BookingResponse {
    private Long id;
    private Long showId;
    private String movieTitle;
    private Booking.BookingStatus status;
    private BigDecimal totalAmount;
    private Payment.PaymentStatus paymentStatus;
    private String transactionId;
    private LocalDateTime createdAt;

    public static BookingResponse from(Booking b, Payment p) {
        BookingResponse r = new BookingResponse();
        r.setId(b.getId());
        r.setShowId(b.getShow().getId());
        r.setMovieTitle(b.getShow().getMovie().getTitle());
        r.setStatus(b.getStatus());
        r.setTotalAmount(b.getTotalAmount());
        r.setCreatedAt(b.getCreatedAt());
        if (p != null) {
            r.setPaymentStatus(p.getStatus());
            r.setTransactionId(p.getTransactionId());
        }
        return r;
    }
}
