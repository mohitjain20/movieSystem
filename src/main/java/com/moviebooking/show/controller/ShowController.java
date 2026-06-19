package com.moviebooking.show.controller;

import com.moviebooking.common.dto.ApiResponse;
import com.moviebooking.show.dto.ShowRequest;
import com.moviebooking.show.dto.ShowSeatResponse;
import com.moviebooking.show.model.Show;
import com.moviebooking.show.service.ShowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class ShowController {
    private final ShowService showService;

    @PostMapping("/api/admin/shows")
    public ResponseEntity<ApiResponse<Show>> create(@Valid @RequestBody ShowRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(showService.createShow(req)));
    }

    @GetMapping("/api/shows")
    public ResponseEntity<ApiResponse<List<Show>>> list(
            @RequestParam(required = false) Long cityId,
            @RequestParam(required = false) Long movieId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.ok(showService.findShows(cityId, movieId, date)));
    }

    @GetMapping("/api/shows/{showId}/seats")
    public ResponseEntity<ApiResponse<List<ShowSeatResponse>>> seats(@PathVariable Long showId) {
        return ResponseEntity.ok(ApiResponse.ok(showService.getShowSeats(showId)));
    }
}
