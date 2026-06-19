package com.moviebooking.pricing;

import com.moviebooking.pricing.model.RefundPolicy;
import com.moviebooking.pricing.model.RefundPolicyTier;
import com.moviebooking.pricing.service.RefundService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RefundServiceTest {
    RefundService refundService = new RefundService();

    private RefundPolicy policy() {
        RefundPolicy p = new RefundPolicy();
        RefundPolicyTier t1 = new RefundPolicyTier(); t1.setHoursBeforeShow(24); t1.setRefundPercentage(100);
        RefundPolicyTier t2 = new RefundPolicyTier(); t2.setHoursBeforeShow(4);  t2.setRefundPercentage(50);
        RefundPolicyTier t3 = new RefundPolicyTier(); t3.setHoursBeforeShow(0);  t3.setRefundPercentage(0);
        p.setTiers(List.of(t1, t2, t3));
        return p;
    }

    @Test void over24h_returns100Percent() {
        BigDecimal refund = refundService.computeRefund(policy(), new BigDecimal("500"),
            LocalDateTime.now().plusHours(48));
        assertEquals(new BigDecimal("500.00"), refund);
    }

    @Test void between4and24h_returns50Percent() {
        BigDecimal refund = refundService.computeRefund(policy(), new BigDecimal("500"),
            LocalDateTime.now().plusHours(12));
        assertEquals(new BigDecimal("250.00"), refund);
    }

    @Test void under4h_returns0Percent() {
        BigDecimal refund = refundService.computeRefund(policy(), new BigDecimal("500"),
            LocalDateTime.now().plusHours(2));
        assertEquals(new BigDecimal("0.00"), refund);
    }

    @Test void noPolicy_returns0() {
        BigDecimal refund = refundService.computeRefund(null, new BigDecimal("500"),
            LocalDateTime.now().plusHours(48));
        assertEquals(BigDecimal.ZERO, refund);
    }
}
