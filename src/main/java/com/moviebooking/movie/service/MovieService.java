package com.moviebooking.movie.service;

import com.moviebooking.movie.dto.MovieRequest;
import com.moviebooking.movie.model.Movie;
import com.moviebooking.movie.repository.MovieRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MovieService {
    private final MovieRepository movieRepository;

    public Movie create(MovieRequest req) {
        Movie movie = new Movie();
        movie.setTitle(req.getTitle());
        movie.setDurationMinutes(req.getDurationMinutes());
        movie.setGenre(req.getGenre());
        return movieRepository.save(movie);
    }

    public List<Movie> findAll() {
        return movieRepository.findAll();
    }
}
