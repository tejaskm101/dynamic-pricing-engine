package com.example.DynamicPricingEngine.dto;

public class PricingResponseDTO {

    private Long flightId;
    private String fareClass;
    private double basePrice;
    private double demandFactor;
    private double seatPressure;
    private double timeFactor;
    private double bookingVelocity;
    private double finalPrice;

    public PricingResponseDTO(
            Long flightId,
            String fareClass,
            double basePrice,
            double demandFactor,
            double seatPressure,
            double timeFactor,
            double bookingVelocity,
            double finalPrice) {

        this.flightId = flightId;
        this.fareClass = fareClass;
        this.basePrice = basePrice;
        this.demandFactor = demandFactor;
        this.seatPressure = seatPressure;
        this.timeFactor = timeFactor;
        this.bookingVelocity = bookingVelocity;
        this.finalPrice = finalPrice;
    }

    public Long getFlightId() {
        return flightId;
    }

    public String getFareClass() {
        return fareClass;
    }

    public double getBasePrice() {
        return basePrice;
    }

    public double getDemandFactor() {
        return demandFactor;
    }

    public double getSeatPressure() {
        return seatPressure;
    }

    public double getTimeFactor() {
        return timeFactor;
    }

    public double getBookingVelocity() {
        return bookingVelocity;
    }

    public double getFinalPrice() {
        return finalPrice;
    }
}
