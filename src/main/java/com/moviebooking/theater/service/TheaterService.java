package com.moviebooking.theater.service;

import com.moviebooking.common.exception.AppException;
import com.moviebooking.theater.dto.*;
import com.moviebooking.theater.model.*;
import com.moviebooking.theater.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TheaterService {
    private final CityRepository cityRepository;
    private final TheaterRepository theaterRepository;
    private final ScreenRepository screenRepository;
    private final SeatRepository seatRepository;

    public City createCity(CityRequest req) {
        City city = new City();
        city.setName(req.getName());
        return cityRepository.save(city);
    }

    public List<City> getAllCities() {
        return cityRepository.findAll();
    }

    public Theater createTheater(TheaterRequest req) {
        City city = cityRepository.findById(req.getCityId())
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "City not found"));
        Theater theater = new Theater();
        theater.setName(req.getName());
        theater.setAddress(req.getAddress());
        theater.setCity(city);
        return theaterRepository.save(theater);
    }

    public List<Theater> getTheatersByCity(Long cityId) {
        if (!cityRepository.existsById(cityId))
            throw new AppException(HttpStatus.NOT_FOUND, "City not found");
        return theaterRepository.findByCityId(cityId);
    }

    @Transactional
    public Screen createScreen(Long theaterId, ScreenRequest req) {
        Theater theater = theaterRepository.findById(theaterId)
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Theater not found"));
        Screen screen = new Screen();
        screen.setName(req.getName());
        screen.setTotalSeats(req.getTotalSeats());
        screen.setTheater(theater);
        return screenRepository.save(screen);
    }

    @Transactional
    public List<Seat> addSeats(Long screenId, List<SeatRequest> seatRequests) {
        Screen screen = screenRepository.findById(screenId)
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Screen not found"));
        List<Seat> seats = seatRequests.stream().map(req -> {
            Seat seat = new Seat();
            seat.setRow(req.getRow());
            seat.setNumber(req.getNumber());
            seat.setType(req.getType());
            seat.setScreen(screen);
            return seat;
        }).toList();
        return seatRepository.saveAll(seats);
    }
}
