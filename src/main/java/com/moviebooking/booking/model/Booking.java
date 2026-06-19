package com.moviebooking.booking.model;

import com.moviebooking.pricing.model.DiscountCode;
import com.moviebooking.show.model.Show;
import com.moviebooking.user.model.User;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
public class Booking {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "user_id") private User user;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "show_id") private Show show;
    @Enumerated(EnumType.STRING) private BookingStatus status;
    private BigDecimal totalAmount;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "discount_code_id") private DiscountCode discountCode;
    private LocalDateTime createdAt;

    public enum BookingStatus { PENDING, CONFIRMED, CANCELLED }
}
