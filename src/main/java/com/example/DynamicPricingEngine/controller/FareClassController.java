package com.example.DynamicPricingEngine.controller;

import com.example.DynamicPricingEngine.entity.FareClass;
import com.example.DynamicPricingEngine.repository.FareClassRepository;
import com.example.DynamicPricingEngine.repository.FlightRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/fare-classes")
public class FareClassController {

    private final FareClassRepository fareClassRepository;
    private final FlightRepository flightRepository;

    public FareClassController(
            FareClassRepository fareClassRepository,
            FlightRepository flightRepository) {
        this.fareClassRepository = fareClassRepository;
        this.flightRepository = flightRepository;
    }

    @PostMapping
    public ResponseEntity<FareClass> createFareClass(
            @RequestParam Long flightId,
            @RequestBody FareClass fareClass) {

        return flightRepository.findById(flightId)
                .map(flight -> {
                    fareClass.setFlight(flight);
                    return ResponseEntity.ok(
                            fareClassRepository.save(fareClass)
                    );
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping
    public ResponseEntity<List<FareClass>> getAllFareClasses() {
        return ResponseEntity.ok(fareClassRepository.findAll());
    }
}
