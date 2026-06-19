package com.moviebooking.payment.model;

import com.moviebooking.booking.model.Booking;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "booking_id") private Booking booking;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING) private PaymentStatus status;
    private String transactionId;
    private LocalDateTime createdAt;

    public enum PaymentStatus { PENDING, SUCCESS, FAILED, REFUNDED }
}
