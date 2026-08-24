package com.example.DynamicPricingEngine.controller;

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
    public ResponseEntity<Double> getPrice(
            @RequestParam Long flightId,
            @RequestParam Long fareClassId) {

        double price = pricingService.calculatePrice(
                flightId,
                fareClassId
        );

        return ResponseEntity.ok(price);
    }
}