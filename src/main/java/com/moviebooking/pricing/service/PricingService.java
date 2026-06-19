package com.moviebooking.pricing.service;

import com.moviebooking.pricing.model.PricingTier;
import com.moviebooking.pricing.repository.PricingTierRepository;
import com.moviebooking.theater.model.Seat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PricingService {
    private final PricingTierRepository pricingTierRepository;

    public BigDecimal computePrice(BigDecimal basePrice, Seat.SeatType seatType, LocalDateTime showTime) {
        PricingTier.TierType seatTierType = seatType == Seat.SeatType.PREMIUM
            ? PricingTier.TierType.SEAT_PREMIUM : PricingTier.TierType.SEAT_REGULAR;
        BigDecimal seatMultiplier = pricingTierRepository.findByTierType(seatTierType)
            .map(PricingTier::getMultiplier).orElse(BigDecimal.ONE);
        DayOfWeek day = showTime.getDayOfWeek();
        BigDecimal weekendMultiplier = (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY)
            ? pricingTierRepository.findByTierType(PricingTier.TierType.DAY_WEEKEND)
                .map(PricingTier::getMultiplier).orElse(BigDecimal.ONE)
            : BigDecimal.ONE;
        return basePrice.multiply(seatMultiplier).multiply(weekendMultiplier)
            .setScale(2, RoundingMode.HALF_UP);
    }
}
