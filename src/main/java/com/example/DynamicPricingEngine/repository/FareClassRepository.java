package com.example.DynamicPricingEngine.repository;

import com.example.DynamicPricingEngine.entity.FareClass;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FareClassRepository extends JpaRepository<FareClass, Long> {
    List<FareClass> findByFlightId(Long flightId);
}
