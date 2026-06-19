package com.moviebooking.pricing.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
public class DiscountCode {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(unique = true, nullable = false) private String code;
    @Enumerated(EnumType.STRING) private DiscountType type;
    private BigDecimal value;
    private int usageLimit;
    private int usedCount;
    private LocalDateTime expiresAt;

    public enum DiscountType { PERCENTAGE, FLAT }
}
