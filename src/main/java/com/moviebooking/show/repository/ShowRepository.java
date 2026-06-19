package com.moviebooking.show.repository;

import com.moviebooking.show.model.Show;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ShowRepository extends JpaRepository<Show, Long> {
    @Query("SELECT s FROM Show s WHERE (:cityId IS NULL OR s.screen.theater.city.id = :cityId) " +
           "AND (:movieId IS NULL OR s.movie.id = :movieId) " +
           "AND (:date IS NULL OR CAST(s.startTime AS date) = :date) " +
           "AND s.status = 'ACTIVE'")
    List<Show> findByFilters(@Param("cityId") Long cityId, @Param("movieId") Long movieId,
                              @Param("date") LocalDate date);
}
