package com.moviebooking.pricing.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@NoArgsConstructor
public class RefundPolicyTier {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "refund_policy_id") private RefundPolicy refundPolicy;
    private int hoursBeforeShow;
    private int refundPercentage;
}
