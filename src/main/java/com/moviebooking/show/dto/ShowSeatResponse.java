package com.moviebooking.show.dto;

import com.moviebooking.show.model.ShowSeat;
import com.moviebooking.theater.model.Seat;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ShowSeatResponse {
    private Long id;
    private String row;
    private int number;
    private Seat.SeatType seatType;
    private ShowSeat.SeatStatus status;
    private BigDecimal price;

    public static ShowSeatResponse from(ShowSeat ss) {
        ShowSeatResponse r = new ShowSeatResponse();
        r.setId(ss.getId());
        r.setRow(ss.getSeat().getRow());
        r.setNumber(ss.getSeat().getNumber());
        r.setSeatType(ss.getSeat().getType());
        r.setStatus(ss.getStatus());
        r.setPrice(ss.getPrice());
        return r;
    }
}
