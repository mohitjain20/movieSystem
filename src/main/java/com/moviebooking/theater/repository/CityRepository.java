package com.moviebooking.theater.repository;

import com.moviebooking.theater.model.City;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CityRepository extends JpaRepository<City, Long> {}
