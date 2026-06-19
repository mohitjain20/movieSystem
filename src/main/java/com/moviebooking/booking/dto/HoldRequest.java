package com.moviebooking.booking.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class HoldRequest {
    @NotNull private Long showId;
    @NotEmpty @Size(min = 1, max = 10) private List<Long> seatIds;
}
