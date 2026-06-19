package com.moviebooking.theater.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ScreenRequest {
    @NotBlank private String name;
    @Min(1) private int totalSeats;
}
