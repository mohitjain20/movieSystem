package com.moviebooking.pricing;

import com.moviebooking.pricing.model.PricingTier;
import com.moviebooking.pricing.repository.PricingTierRepository;
import com.moviebooking.pricing.service.PricingService;
import com.moviebooking.theater.model.Seat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PricingServiceTest {
    @Mock PricingTierRepository pricingTierRepository;
    @InjectMocks PricingService pricingService;

    @Test
    void premiumWeekendSeat_stacksMultipliers() {
        PricingTier premium = new PricingTier(); premium.setMultiplier(new BigDecimal("1.5"));
        PricingTier weekend = new PricingTier(); weekend.setMultiplier(new BigDecimal("1.2"));
        when(pricingTierRepository.findByTierType(PricingTier.TierType.SEAT_PREMIUM)).thenReturn(Optional.of(premium));
        when(pricingTierRepository.findByTierType(PricingTier.TierType.DAY_WEEKEND)).thenReturn(Optional.of(weekend));

        LocalDateTime saturday = LocalDateTime.of(2025, 1, 4, 14, 0); // Saturday
        BigDecimal price = pricingService.computePrice(new BigDecimal("200"), Seat.SeatType.PREMIUM, saturday);
        assertEquals(new BigDecimal("360.00"), price);
    }

    @Test
    void regularWeekdaySeat_noMultiplier() {
        PricingTier regular = new PricingTier(); regular.setMultiplier(BigDecimal.ONE);
        when(pricingTierRepository.findByTierType(PricingTier.TierType.SEAT_REGULAR)).thenReturn(Optional.of(regular));

        LocalDateTime monday = LocalDateTime.of(2025, 1, 6, 14, 0); // Monday
        BigDecimal price = pricingService.computePrice(new BigDecimal("200"), Seat.SeatType.REGULAR, monday);
        assertEquals(new BigDecimal("200.00"), price);
    }
}
