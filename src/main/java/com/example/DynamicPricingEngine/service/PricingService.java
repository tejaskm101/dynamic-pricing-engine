package com.example.DynamicPricingEngine.service;

import com.example.DynamicPricingEngine.dto.PricingResponseDTO;
import com.example.DynamicPricingEngine.entity.FareClass;
import com.example.DynamicPricingEngine.entity.Flight;
import com.example.DynamicPricingEngine.repository.BookingRepository;
import com.example.DynamicPricingEngine.repository.FlightRepository;
import com.example.DynamicPricingEngine.repository.FareClassRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
public class PricingService {
    private final FlightRepository flightRepository;
    private final BookingRepository bookingRepository;
    private final FareClassRepository fareClassRepository;
    private final PriceCacheService priceCacheService;

    public PricingService(
            FlightRepository flightRepository,
            BookingRepository bookingRepository, FareClassRepository fareClassRepository, PriceCacheService priceCacheService) {
        this.flightRepository = flightRepository;
        this.bookingRepository = bookingRepository;
        this.fareClassRepository = fareClassRepository;
        this.priceCacheService = priceCacheService;
    }
    //S Calculation
    public double calculateSeatPressure(Long flightId) {
        Flight flight = flightRepository.findById(flightId)
                .orElseThrow(() -> new RuntimeException("Flight not found"));
        long bookingCount = bookingRepository.countByFlightId(flightId);

        return (double) bookingCount / flight.getCapacity();
    }
    //D Calculation
    public double calculateDemandFactor(Long flightId) {
        Flight flight = flightRepository.findById(flightId)
                .orElseThrow(() -> new RuntimeException("Flight not found"));

        long actualBookings = bookingRepository.countByFlightId(flightId);

        double bookingCurve = calculateBookingCurve(flight.getDepartureTime());

        double expectedBookings = flight.getCapacity() * bookingCurve;

        if (expectedBookings == 0) {
            return 0;
        }
        return actualBookings / expectedBookings;
    }
    //Simple piecewise Booking Curve for D
    private double calculateBookingCurve(LocalDateTime departureTime) {
        long daysUntilDeparture =
                ChronoUnit.DAYS.between(
                        LocalDateTime.now(),
                        departureTime
                );
        if (daysUntilDeparture >= 30) {
            return 0.10;
        } else if (daysUntilDeparture >= 20) {
            return 0.20;
        } else if (daysUntilDeparture >= 10) {
            return 0.40;
        } else if (daysUntilDeparture >= 5) {
            return 0.60;
        } else if (daysUntilDeparture >= 2) {
            return 0.80;
        } else {
            return 0.90;
        }
    }
    //T Calculation
    public double calculateTimeFactor(Long flightId) {

        Flight flight = flightRepository.findById(flightId)
                .orElseThrow(() -> new RuntimeException("Flight not found"));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime departure = flight.getDepartureTime();

        long hoursRemaining = ChronoUnit.HOURS.between(now, departure);

        double pricingWindow = 30.0 * 24.0;

        double timeFactor = 1 - (hoursRemaining / pricingWindow);

        return Math.max(0.0, Math.min(1.0, timeFactor));
    }
    //V calculation
    public double calculateBookingVelocity(Long flightId) {

        Flight flight = flightRepository.findById(flightId)
                .orElseThrow(() -> new RuntimeException("Flight not found"));

        LocalDateTime twentyFourHoursAgo =
                LocalDateTime.now().minusHours(24);

        long recentBookings =
                bookingRepository.countByFlightIdAndBookedAtAfter(
                        flightId,
                        twentyFourHoursAgo
                );

        return (double) recentBookings / flight.getCapacity();
    }
    //Calculate Price
    public PricingResponseDTO calculatePrice(
            Long flightId,
            Long fareClassId) {

        PricingResponseDTO cachedPricing =
                priceCacheService.getPrice(
                        flightId,
                        fareClassId
                );

        if (cachedPricing != null) {
            return cachedPricing;
        }

        FareClass fareClass =
                fareClassRepository.findById(fareClassId)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Fare class not found"
                                ));

        double basePrice = fareClass.getPrice();

        double D = calculateDemandFactor(flightId);
        double S = calculateSeatPressure(flightId);
        double T = calculateTimeFactor(flightId);
        double V = calculateBookingVelocity(flightId);

        double price = basePrice * (
                1
                        + 0.4 * D
                        + 0.3 * S
                        + 0.2 * T
                        + 0.1 * V
        );

        double finalPrice =
                Math.round(price * 100.0) / 100.0;

        PricingResponseDTO pricingResponse =
                new PricingResponseDTO(
                        flightId,
                        fareClass.getName(),
                        basePrice,
                        D,
                        S,
                        T,
                        V,
                        finalPrice
                );

        priceCacheService.cachePrice(
                flightId,
                fareClassId,
                pricingResponse
        );

        return pricingResponse;
    }
}
