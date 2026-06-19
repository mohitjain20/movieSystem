package com.moviebooking.booking.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
public class HoldResponse {
    private Long bookingId;
    private List<Long> seatIds;
    private LocalDateTime holdExpiresAt;
    private BigDecimal totalAmount;
}
