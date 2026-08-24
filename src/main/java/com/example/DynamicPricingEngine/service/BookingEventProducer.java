package com.example.DynamicPricingEngine.service;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class BookingEventProducer {

    private static final String TOPIC = "booking-events";

    private final KafkaTemplate<String, String> kafkaTemplate;

    public BookingEventProducer(
            KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishBookingEvent(Long flightId) {

        String message = "Booking created for flight: " + flightId;

        kafkaTemplate.send(TOPIC, flightId.toString(), message);
    }
}
