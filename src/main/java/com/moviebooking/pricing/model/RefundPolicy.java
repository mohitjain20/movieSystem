package com.moviebooking.pricing.model;

import com.moviebooking.show.model.Show;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Entity
@Data
@NoArgsConstructor
public class RefundPolicy {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "show_id") private Show show;
    @OneToMany(mappedBy = "refundPolicy", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("hoursBeforeShow DESC")
    private List<RefundPolicyTier> tiers = new ArrayList<>();
}
