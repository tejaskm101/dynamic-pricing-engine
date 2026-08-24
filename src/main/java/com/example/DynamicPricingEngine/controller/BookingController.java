package com.example.DynamicPricingEngine.controller;

import com.example.DynamicPricingEngine.dto.BookingRequestDTO;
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
            @RequestBody BookingRequestDTO request) {

        return ResponseEntity.ok(
                bookingService.createBooking(
                        request.getFlightId(),
                        request.getFareClassId(),
                        request.getCustomerId()
                )
        );
    }
}
