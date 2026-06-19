package com.moviebooking.pricing.service;

import com.moviebooking.pricing.model.RefundPolicy;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
public class RefundService {

    public BigDecimal computeRefund(RefundPolicy policy, BigDecimal totalAmount, LocalDateTime showTime) {
        if (policy == null) return BigDecimal.ZERO;
        long hoursUntilShow = ChronoUnit.HOURS.between(LocalDateTime.now(), showTime);
        return policy.getTiers().stream()
            .filter(t -> hoursUntilShow >= t.getHoursBeforeShow())
            .findFirst()
            .map(t -> totalAmount.multiply(BigDecimal.valueOf(t.getRefundPercentage()))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP))
            .orElse(BigDecimal.ZERO);
    }
}
