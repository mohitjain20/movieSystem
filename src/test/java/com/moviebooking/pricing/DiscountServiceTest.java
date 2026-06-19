package com.moviebooking.pricing;

import com.moviebooking.common.exception.AppException;
import com.moviebooking.pricing.model.DiscountCode;
import com.moviebooking.pricing.service.DiscountService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class DiscountServiceTest {
    DiscountService discountService = new DiscountService();

    private DiscountCode code(DiscountCode.DiscountType type, String value, LocalDateTime expiresAt) {
        DiscountCode c = new DiscountCode();
        c.setType(type); c.setValue(new BigDecimal(value)); c.setExpiresAt(expiresAt);
        return c;
    }

    @Test void percentageDiscount_appliesCorrectly() {
        BigDecimal result = discountService.apply(code(DiscountCode.DiscountType.PERCENTAGE, "20", null), new BigDecimal("500"));
        assertEquals(new BigDecimal("400.00"), result);
    }

    @Test void flatDiscount_appliesCorrectly() {
        BigDecimal result = discountService.apply(code(DiscountCode.DiscountType.FLAT, "100", null), new BigDecimal("500"));
        assertEquals(new BigDecimal("400"), result);
    }

    @Test void flatDiscount_doesNotGoBelowZero() {
        BigDecimal result = discountService.apply(code(DiscountCode.DiscountType.FLAT, "600", null), new BigDecimal("500"));
        assertEquals(BigDecimal.ZERO, result);
    }

    @Test void expiredCode_throwsBadRequest() {
        DiscountCode expired = code(DiscountCode.DiscountType.PERCENTAGE, "10", LocalDateTime.now().minusDays(1));
        assertThrows(AppException.class, () -> discountService.apply(expired, new BigDecimal("500")));
    }
}
