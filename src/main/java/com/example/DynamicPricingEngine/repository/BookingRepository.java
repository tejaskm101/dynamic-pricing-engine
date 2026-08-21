package com.example.DynamicPricingEngine.repository;

import com.example.DynamicPricingEngine.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    long countByFlightId(Long flightId);

    long countByFlightIdAndBookedAtAfter(
            Long flightId,
            LocalDateTime timestamp
    );
}
