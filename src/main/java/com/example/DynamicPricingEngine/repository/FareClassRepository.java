package com.example.DynamicPricingEngine.repository;

import com.example.DynamicPricingEngine.entity.FareClass;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FareClassRepository extends JpaRepository<FareClass, Long> {
}
