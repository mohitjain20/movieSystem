package com.moviebooking.movie.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MovieRequest {
    @NotBlank private String title;
    @Min(1) private int durationMinutes;
    private String genre;
}
