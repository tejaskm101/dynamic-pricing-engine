package com.example.DynamicPricingEngine.repository;

import com.example.DynamicPricingEngine.entity.Flight;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FlightRepository extends JpaRepository<Flight, Long> {
}
