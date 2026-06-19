package com.moviebooking.theater.controller;

import com.moviebooking.common.dto.ApiResponse;
import com.moviebooking.theater.dto.ScreenRequest;
import com.moviebooking.theater.dto.SeatRequest;
import com.moviebooking.theater.dto.TheaterRequest;
import com.moviebooking.theater.model.Screen;
import com.moviebooking.theater.model.Seat;
import com.moviebooking.theater.model.Theater;
import com.moviebooking.theater.service.TheaterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/theaters")
@RequiredArgsConstructor
public class TheaterController {
    private final TheaterService theaterService;

    @PostMapping
    public ResponseEntity<ApiResponse<Theater>> create(@Valid @RequestBody TheaterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(theaterService.createTheater(req)));
    }

    @PostMapping("/{theaterId}/screens")
    public ResponseEntity<ApiResponse<Screen>> addScreen(@PathVariable Long theaterId,
            @Valid @RequestBody ScreenRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(theaterService.createScreen(theaterId, req)));
    }

    @PostMapping("/screens/{screenId}/seats")
    public ResponseEntity<ApiResponse<List<Seat>>> addSeats(@PathVariable Long screenId,
            @Valid @RequestBody List<SeatRequest> req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(theaterService.addSeats(screenId, req)));
    }
}
