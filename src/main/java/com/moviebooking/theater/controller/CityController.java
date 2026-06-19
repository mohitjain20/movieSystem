package com.moviebooking.theater.controller;

import com.moviebooking.common.dto.ApiResponse;
import com.moviebooking.theater.dto.CityRequest;
import com.moviebooking.theater.model.City;
import com.moviebooking.theater.model.Theater;
import com.moviebooking.theater.service.TheaterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class CityController {
    private final TheaterService theaterService;

    @PostMapping("/api/admin/cities")
    public ResponseEntity<ApiResponse<City>> create(@Valid @RequestBody CityRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(theaterService.createCity(req)));
    }

    @GetMapping("/api/cities")
    public ResponseEntity<ApiResponse<List<City>>> list() {
        return ResponseEntity.ok(ApiResponse.ok(theaterService.getAllCities()));
    }

    @GetMapping("/api/cities/{cityId}/theaters")
    public ResponseEntity<ApiResponse<List<Theater>>> theaters(@PathVariable Long cityId) {
        return ResponseEntity.ok(ApiResponse.ok(theaterService.getTheatersByCity(cityId)));
    }
}
