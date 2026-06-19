package com.moviebooking.integration;

import com.moviebooking.booking.dto.HoldRequest;
import com.moviebooking.booking.service.BookingService;
import com.moviebooking.common.exception.AppException;
import com.moviebooking.movie.model.Movie;
import com.moviebooking.movie.repository.MovieRepository;
import com.moviebooking.show.model.Show;
import com.moviebooking.show.model.ShowSeat;
import com.moviebooking.show.repository.ShowRepository;
import com.moviebooking.show.repository.ShowSeatRepository;
import com.moviebooking.theater.model.*;
import com.moviebooking.theater.repository.*;
import com.moviebooking.user.model.User;
import com.moviebooking.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConcurrentBookingTest extends AbstractIntegrationTest {

    @Autowired BookingService bookingService;
    @Autowired UserRepository userRepository;
    @Autowired MovieRepository movieRepository;
    @Autowired CityRepository cityRepository;
    @Autowired TheaterRepository theaterRepository;
    @Autowired ScreenRepository screenRepository;
    @Autowired SeatRepository seatRepository;
    @Autowired ShowRepository showRepository;
    @Autowired ShowSeatRepository showSeatRepository;
    @Autowired PasswordEncoder passwordEncoder;

    User customer1, customer2;
    ShowSeat targetSeat;
    Show show;

    @BeforeEach
    void setup() {
        customer1 = createUser("c1_concurrent@test.com");
        customer2 = createUser("c2_concurrent@test.com");

        Movie movie = new Movie(); movie.setTitle("Concurrent Movie"); movie.setDurationMinutes(120); movie.setGenre("Drama");
        movie = movieRepository.save(movie);

        City city = new City(); city.setName("ConcurrentCity_" + System.currentTimeMillis()); city = cityRepository.save(city);
        Theater theater = new Theater(); theater.setName("ConcurrentTheater"); theater.setCity(city);
        theater = theaterRepository.save(theater);
        Screen screen = new Screen(); screen.setName("S1"); screen.setTotalSeats(1); screen.setTheater(theater);
        screen = screenRepository.save(screen);

        Seat seat = new Seat(); seat.setRow("A"); seat.setNumber(1); seat.setType(Seat.SeatType.REGULAR); seat.setScreen(screen);
        seat = seatRepository.save(seat);

        show = new Show(); show.setMovie(movie); show.setScreen(screen);
        show.setStartTime(LocalDateTime.now().plusDays(1));
        show.setEndTime(LocalDateTime.now().plusDays(1).plusHours(2));
        show.setStatus(Show.ShowStatus.ACTIVE); show.setBasePrice(new BigDecimal("100"));
        show = showRepository.save(show);

        targetSeat = new ShowSeat(); targetSeat.setShow(show); targetSeat.setSeat(seat);
        targetSeat.setStatus(ShowSeat.SeatStatus.AVAILABLE); targetSeat.setPrice(new BigDecimal("100.00"));
        targetSeat = showSeatRepository.save(targetSeat);
    }

    @Test
    void twoUsersBookSameSeat_onlyOneSucceeds() throws Exception {
        Long seatId = targetSeat.getId();
        Long showId = show.getId();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<Integer>> results = new ArrayList<>();

        for (User user : List.of(customer1, customer2)) {
            results.add(pool.submit(() -> {
                try {
                    HoldRequest req = new HoldRequest();
                    req.setShowId(showId);
                    req.setSeatIds(List.of(seatId));
                    bookingService.holdSeats(req, user);
                    return 200;
                } catch (AppException e) {
                    return e.getStatus().value();
                } catch (Exception e) {
                    return 409;
                }
            }));
        }
        pool.shutdown();
        pool.awaitTermination(15, TimeUnit.SECONDS);

        long successes = results.stream()
            .map(f -> { try { return f.get(); } catch (Exception e) { return 500; } })
            .filter(code -> code == 200).count();

        assertEquals(1, successes, "Exactly one booking should succeed");
    }

    private User createUser(String email) {
        User u = new User();
        u.setEmail(email); u.setPasswordHash(passwordEncoder.encode("pass"));
        u.setName("Test User"); u.setRole(User.Role.CUSTOMER);
        return userRepository.save(u);
    }
}
