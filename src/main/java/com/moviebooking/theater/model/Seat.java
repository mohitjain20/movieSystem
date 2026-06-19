package com.moviebooking.theater.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@NoArgsConstructor
public class Seat {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String row;
    private int number;
    @Enumerated(EnumType.STRING) private SeatType type;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "screen_id") private Screen screen;

    public enum SeatType { REGULAR, PREMIUM }
}
