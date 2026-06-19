package com.moviebooking.theater.dto;

import com.moviebooking.theater.model.Seat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SeatRequest {
    @NotBlank private String row;
    @NotNull private Integer number;
    @NotNull private Seat.SeatType type;
}
