package com.moviebooking.payment.service;

import com.moviebooking.booking.model.Booking;
import com.moviebooking.payment.model.Payment;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class MockPaymentService {

    public Payment charge(Booking booking, BigDecimal amount) {
        Payment p = new Payment();
        p.setBooking(booking);
        p.setAmount(amount);
        p.setCreatedAt(LocalDateTime.now());
        boolean success = Math.random() < 0.95;
        p.setStatus(success ? Payment.PaymentStatus.SUCCESS : Payment.PaymentStatus.FAILED);
        p.setTransactionId(success ? UUID.randomUUID().toString() : null);
        return p;
    }

    public void refund(Payment payment, BigDecimal refundAmount) {
        payment.setStatus(Payment.PaymentStatus.REFUNDED);
    }
}
