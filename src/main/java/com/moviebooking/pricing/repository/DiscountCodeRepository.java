package com.moviebooking.pricing.repository;

import com.moviebooking.pricing.model.DiscountCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DiscountCodeRepository extends JpaRepository<DiscountCode, Long> {
    Optional<DiscountCode> findByCode(String code);

    @Modifying
    @Query("UPDATE DiscountCode d SET d.usedCount = d.usedCount + 1 WHERE d.id = :id AND d.usedCount < d.usageLimit")
    int incrementUsedCount(@Param("id") Long id);
}
