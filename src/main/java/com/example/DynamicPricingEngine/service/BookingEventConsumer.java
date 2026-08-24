package com.example.DynamicPricingEngine.service;

import com.example.DynamicPricingEngine.entity.FareClass;
import com.example.DynamicPricingEngine.repository.FareClassRepository;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BookingEventConsumer {
    private final PriceCacheService priceCacheService;
    private final FareClassRepository fareClassRepository;

    public BookingEventConsumer(
            PriceCacheService priceCacheService, FareClassRepository fareClassRepository) {
        this.priceCacheService = priceCacheService;
        this.fareClassRepository = fareClassRepository;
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

        List<FareClass> fareClasses =
                fareClassRepository.findByFlightId(flightId);

        for (FareClass fareClass : fareClasses) {

            priceCacheService.invalidatePrice(
                    flightId,
                    fareClass.getId()
            );
        }
    }
}
