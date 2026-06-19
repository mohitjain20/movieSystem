package com.moviebooking.pricing.controller;

import com.moviebooking.common.exception.AppException;
import com.moviebooking.common.dto.ApiResponse;
import com.moviebooking.pricing.dto.DiscountCodeRequest;
import com.moviebooking.pricing.dto.PricingTierRequest;
import com.moviebooking.pricing.dto.RefundPolicyRequest;
import com.moviebooking.pricing.model.DiscountCode;
import com.moviebooking.pricing.model.PricingTier;
import com.moviebooking.pricing.model.RefundPolicy;
import com.moviebooking.pricing.model.RefundPolicyTier;
import com.moviebooking.pricing.repository.DiscountCodeRepository;
import com.moviebooking.pricing.repository.PricingTierRepository;
import com.moviebooking.pricing.repository.RefundPolicyRepository;
import com.moviebooking.show.model.Show;
import com.moviebooking.show.repository.ShowRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class PricingController {
    private final PricingTierRepository pricingTierRepository;
    private final DiscountCodeRepository discountCodeRepository;
    private final RefundPolicyRepository refundPolicyRepository;
    private final ShowRepository showRepository;

    @PostMapping("/pricing-tiers")
    public ResponseEntity<ApiResponse<PricingTier>> upsertTier(@Valid @RequestBody PricingTierRequest req) {
        PricingTier tier = pricingTierRepository.findByTierType(req.getTierType())
            .orElse(new PricingTier());
        tier.setTierType(req.getTierType());
        tier.setMultiplier(req.getMultiplier());
        return ResponseEntity.ok(ApiResponse.ok(pricingTierRepository.save(tier)));
    }

    @PostMapping("/discount-codes")
    public ResponseEntity<ApiResponse<DiscountCode>> createDiscount(@Valid @RequestBody DiscountCodeRequest req) {
        DiscountCode code = new DiscountCode();
        code.setCode(req.getCode());
        code.setType(req.getType());
        code.setValue(req.getValue());
        code.setUsageLimit(req.getUsageLimit());
        code.setExpiresAt(req.getExpiresAt());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(discountCodeRepository.save(code)));
    }

    @PutMapping("/discount-codes/{id}")
    public ResponseEntity<ApiResponse<DiscountCode>> updateDiscount(@PathVariable Long id,
            @Valid @RequestBody DiscountCodeRequest req) {
        DiscountCode code = discountCodeRepository.findById(id)
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Discount code not found"));
        code.setCode(req.getCode());
        code.setType(req.getType());
        code.setValue(req.getValue());
        code.setUsageLimit(req.getUsageLimit());
        code.setExpiresAt(req.getExpiresAt());
        return ResponseEntity.ok(ApiResponse.ok(discountCodeRepository.save(code)));
    }

    @PostMapping("/shows/{showId}/refund-policy")
    public ResponseEntity<ApiResponse<RefundPolicy>> setRefundPolicy(@PathVariable Long showId,
            @RequestBody RefundPolicyRequest req) {
        Show show = showRepository.findById(showId)
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Show not found"));
        RefundPolicy policy = refundPolicyRepository.findByShowId(showId).orElse(new RefundPolicy());
        policy.setShow(show);
        policy.getTiers().clear();
        List<RefundPolicyTier> tiers = req.getTiers().stream().map(t -> {
            RefundPolicyTier tier = new RefundPolicyTier();
            tier.setHoursBeforeShow(t.getHoursBeforeShow());
            tier.setRefundPercentage(t.getRefundPercentage());
            tier.setRefundPolicy(policy);
            return tier;
        }).toList();
        policy.getTiers().addAll(tiers);
        return ResponseEntity.ok(ApiResponse.ok(refundPolicyRepository.save(policy)));
    }
}
