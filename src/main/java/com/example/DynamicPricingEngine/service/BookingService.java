package com.example.DynamicPricingEngine.service;

import com.example.DynamicPricingEngine.entity.Booking;
import com.example.DynamicPricingEngine.entity.FareClass;
import com.example.DynamicPricingEngine.entity.Flight;
import com.example.DynamicPricingEngine.repository.BookingRepository;
import com.example.DynamicPricingEngine.repository.FareClassRepository;
import com.example.DynamicPricingEngine.repository.FlightRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final FlightRepository flightRepository;
    private final FareClassRepository fareClassRepository;
    private final BookingEventProducer bookingEventProducer;

    public BookingService(
            BookingRepository bookingRepository,
            FlightRepository flightRepository,
            FareClassRepository fareClassRepository, BookingEventProducer bookingEventProducer) {
        this.bookingRepository = bookingRepository;
        this.flightRepository = flightRepository;
        this.fareClassRepository = fareClassRepository;
        this.bookingEventProducer = bookingEventProducer;
    }

    public List<Booking> getAllBookings() {
        return bookingRepository.findAll();
    }

    public Booking createBooking(
            Long flightId,
            Long fareClassId,
            String customerId) {

        Flight flight = flightRepository.findById(flightId)
                .orElseThrow(() -> new RuntimeException("Flight not found"));

        FareClass fareClass = fareClassRepository.findById(fareClassId)
                .orElseThrow(() -> new RuntimeException("Fare class not found"));

        Booking booking = new Booking();
        booking.setFlight(flight);
        booking.setFareClass(fareClass);
        booking.setCustomerId(customerId);
        booking.setBookedAt(LocalDateTime.now());

        Booking savedBooking = bookingRepository.save(booking);

        bookingEventProducer.publishBookingEvent(flightId);

        return savedBooking;
    }
}
