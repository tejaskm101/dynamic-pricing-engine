package com.example.DynamicPricingEngine.controller;

import com.example.DynamicPricingEngine.dto.PricingResponseDTO;
import com.example.DynamicPricingEngine.service.PricingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/pricing")
public class PricingController {

    private final PricingService pricingService;

    public PricingController(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    @GetMapping
    public ResponseEntity<PricingResponseDTO> getPrice(
            @RequestParam Long flightId,
            @RequestParam Long fareClassId) {

        PricingResponseDTO pricing =
                pricingService.calculatePrice(
                        flightId,
                        fareClassId
                );

        return ResponseEntity.ok(pricing);
    }
}