package com.moviebooking.show.model;

import com.moviebooking.theater.model.Seat;
import com.moviebooking.user.model.User;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Data
@NoArgsConstructor
@Table(name = "show_seat", indexes = {
    @Index(name = "idx_show_seat_show_status", columnList = "show_id,status"),
    @Index(name = "idx_show_seat_hold_expires", columnList = "status,hold_expires_at")
})
public class ShowSeat {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "show_id") private Show show;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "seat_id") private Seat seat;
    @Enumerated(EnumType.STRING) private SeatStatus status;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "held_by_user_id") private User heldByUser;
    private LocalDateTime holdExpiresAt;
    private BigDecimal price;
    @Version private Long version;

    public enum SeatStatus { AVAILABLE, HELD, BOOKED }
}
