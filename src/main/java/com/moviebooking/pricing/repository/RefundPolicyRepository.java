package com.moviebooking.pricing.repository;

import com.moviebooking.pricing.model.RefundPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RefundPolicyRepository extends JpaRepository<RefundPolicy, Long> {
    Optional<RefundPolicy> findByShowId(Long showId);
}
