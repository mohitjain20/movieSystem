package com.moviebooking.pricing.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Entity
@Data
@NoArgsConstructor
public class PricingTier {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Enumerated(EnumType.STRING) @Column(unique = true) private TierType tierType;
    private BigDecimal multiplier;

    public enum TierType { SEAT_REGULAR, SEAT_PREMIUM, DAY_WEEKEND }
}
