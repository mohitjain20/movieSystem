package com.moviebooking.show.model;

import com.moviebooking.movie.model.Movie;
import com.moviebooking.theater.model.Screen;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
public class Show {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "movie_id") private Movie movie;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "screen_id") private Screen screen;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    @Enumerated(EnumType.STRING) private ShowStatus status;
    private BigDecimal basePrice;

    public enum ShowStatus { ACTIVE, CANCELLED }
}
