package com.moviebooking.pricing.dto;

import lombok.Data;

import java.util.List;

@Data
public class RefundPolicyRequest {
    private List<TierDto> tiers;

    @Data
    public static class TierDto {
        private int hoursBeforeShow;
        private int refundPercentage;
    }
}
