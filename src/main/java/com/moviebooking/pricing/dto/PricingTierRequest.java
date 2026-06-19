package com.moviebooking.pricing.dto;

import com.moviebooking.pricing.model.PricingTier;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PricingTierRequest {
    @NotNull private PricingTier.TierType tierType;
    @NotNull @Positive private BigDecimal multiplier;
}
