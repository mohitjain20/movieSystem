package com.moviebooking.show.service;

import com.moviebooking.common.exception.AppException;
import com.moviebooking.movie.model.Movie;
import com.moviebooking.movie.repository.MovieRepository;
import com.moviebooking.pricing.service.PricingService;
import com.moviebooking.show.dto.ShowRequest;
import com.moviebooking.show.dto.ShowSeatResponse;
import com.moviebooking.show.model.Show;
import com.moviebooking.show.model.ShowSeat;
import com.moviebooking.show.repository.ShowRepository;
import com.moviebooking.show.repository.ShowSeatRepository;
import com.moviebooking.theater.model.Screen;
import com.moviebooking.theater.model.Seat;
import com.moviebooking.theater.repository.ScreenRepository;
import com.moviebooking.theater.repository.SeatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ShowService {
    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final MovieRepository movieRepository;
    private final ScreenRepository screenRepository;
    private final SeatRepository seatRepository;
    private final PricingService pricingService;

    @Transactional
    public Show createShow(ShowRequest req) {
        Movie movie = movieRepository.findById(req.getMovieId())
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Movie not found"));
        Screen screen = screenRepository.findById(req.getScreenId())
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Screen not found"));

        Show show = new Show();
        show.setMovie(movie);
        show.setScreen(screen);
        show.setStartTime(req.getStartTime());
        show.setEndTime(req.getEndTime());
        show.setStatus(Show.ShowStatus.ACTIVE);
        show.setBasePrice(req.getBasePrice());
        showRepository.save(show);

        List<Seat> seats = seatRepository.findByScreenId(screen.getId());
        List<ShowSeat> showSeats = seats.stream().map(seat -> {
            ShowSeat ss = new ShowSeat();
            ss.setShow(show);
            ss.setSeat(seat);
            ss.setStatus(ShowSeat.SeatStatus.AVAILABLE);
            ss.setPrice(pricingService.computePrice(req.getBasePrice(), seat.getType(), req.getStartTime()));
            return ss;
        }).toList();
        showSeatRepository.saveAll(showSeats);
        return show;
    }

    public List<Show> findShows(Long cityId, Long movieId, LocalDate date) {
        return showRepository.findByFilters(cityId, movieId, date);
    }

    public List<ShowSeatResponse> getShowSeats(Long showId) {
        if (!showRepository.existsById(showId))
            throw new AppException(HttpStatus.NOT_FOUND, "Show not found");
        return showSeatRepository.findByShowId(showId).stream()
            .map(ShowSeatResponse::from).toList();
    }
}
