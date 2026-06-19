package com.moviebooking.theater.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@NoArgsConstructor
public class Screen {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String name;
    private int totalSeats;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "theater_id") private Theater theater;
}
