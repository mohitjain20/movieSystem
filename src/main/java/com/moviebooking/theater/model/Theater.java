package com.moviebooking.theater.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@NoArgsConstructor
public class Theater {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String name;
    private String address;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "city_id") private City city;
}
