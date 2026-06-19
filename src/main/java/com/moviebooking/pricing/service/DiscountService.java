package com.moviebooking.pricing.service;

import com.moviebooking.common.exception.AppException;
import com.moviebooking.pricing.model.DiscountCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Service
public class DiscountService {

    public BigDecimal apply(DiscountCode code, BigDecimal total) {
        if (code.getExpiresAt() != null && code.getExpiresAt().isBefore(LocalDateTime.now()))
            throw new AppException(HttpStatus.BAD_REQUEST, "Discount code has expired");
        return switch (code.getType()) {
            case PERCENTAGE -> total.multiply(
                BigDecimal.ONE.subtract(code.getValue().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP)))
                .setScale(2, RoundingMode.HALF_UP).max(BigDecimal.ZERO);
            case FLAT -> total.subtract(code.getValue()).max(BigDecimal.ZERO);
        };
    }
}
