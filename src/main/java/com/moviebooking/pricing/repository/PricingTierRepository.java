package com.moviebooking.pricing.repository;

import com.moviebooking.pricing.model.PricingTier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PricingTierRepository extends JpaRepository<PricingTier, Long> {
    Optional<PricingTier> findByTierType(PricingTier.TierType tierType);
}
