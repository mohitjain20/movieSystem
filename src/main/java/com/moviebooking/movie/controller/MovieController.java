package com.moviebooking.movie.controller;

import com.moviebooking.common.dto.ApiResponse;
import com.moviebooking.movie.dto.MovieRequest;
import com.moviebooking.movie.model.Movie;
import com.moviebooking.movie.service.MovieService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class MovieController {
    private final MovieService movieService;

    @PostMapping("/api/admin/movies")
    public ResponseEntity<ApiResponse<Movie>> create(@Valid @RequestBody MovieRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(movieService.create(req)));
    }

    @GetMapping("/api/movies")
    public ResponseEntity<ApiResponse<List<Movie>>> list() {
        return ResponseEntity.ok(ApiResponse.ok(movieService.findAll()));
    }
}
