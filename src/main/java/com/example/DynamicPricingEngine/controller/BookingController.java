package com.example.DynamicPricingEngine.controller;

import com.example.DynamicPricingEngine.entity.Booking;
import com.example.DynamicPricingEngine.service.BookingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }
    @GetMapping
    public ResponseEntity<List<Booking>> getAllBookings() {
        return ResponseEntity.ok(bookingService.getAllBookings());
    }
    @PostMapping
    public ResponseEntity<Booking> createBooking(
            @RequestParam Long flightId,
            @RequestParam Long fareClassId,
            @RequestParam String customerId) {

        return ResponseEntity.ok(
                bookingService.createBooking(
                        flightId,
                        fareClassId,
                        customerId
                )
        );
    }
}
