package com.example.DynamicPricingEngine.service;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class BookingEventConsumer {
    private final PriceCacheService priceCacheService;

    public BookingEventConsumer(
            PriceCacheService priceCacheService) {
        this.priceCacheService = priceCacheService;
    }

    @KafkaListener(
            topics = "booking-events",
            groupId = "pricing-service"
    )
    public void consumeBookingEvent(String message) {

        System.out.println("Received booking event: " + message);

        Long flightId = Long.parseLong(
                message.replace("Booking created for flight: ", "")
        );

        for (long fareClassId = 1; fareClassId <= 4; fareClassId++) {

            priceCacheService.invalidatePrice(
                    flightId,
                    fareClassId
            );
        }
    }
}
