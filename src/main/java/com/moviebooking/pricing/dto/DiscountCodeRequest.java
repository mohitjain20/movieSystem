package com.moviebooking.pricing.dto;

import com.moviebooking.pricing.model.DiscountCode;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class DiscountCodeRequest {
    @NotBlank private String code;
    @NotNull private DiscountCode.DiscountType type;
    @NotNull @Positive private BigDecimal value;
    @Min(1) private int usageLimit;
    private LocalDateTime expiresAt;
}
