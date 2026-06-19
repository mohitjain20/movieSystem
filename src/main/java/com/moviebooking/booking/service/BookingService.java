package com.moviebooking.booking.service;

import com.moviebooking.booking.dto.*;
import com.moviebooking.booking.model.Booking;
import com.moviebooking.booking.model.BookingSeat;
import com.moviebooking.booking.repository.BookingRepository;
import com.moviebooking.booking.repository.BookingSeatRepository;
import com.moviebooking.common.exception.AppException;
import com.moviebooking.notification.event.BookingCancelledEvent;
import com.moviebooking.notification.event.BookingConfirmedEvent;
import com.moviebooking.notification.event.BookingFailedEvent;
import com.moviebooking.payment.model.Payment;
import com.moviebooking.payment.repository.PaymentRepository;
import com.moviebooking.payment.service.MockPaymentService;
import com.moviebooking.pricing.model.DiscountCode;
import com.moviebooking.pricing.model.RefundPolicy;
import com.moviebooking.pricing.repository.DiscountCodeRepository;
import com.moviebooking.pricing.repository.RefundPolicyRepository;
import com.moviebooking.pricing.service.DiscountService;
import com.moviebooking.pricing.service.RefundService;
import com.moviebooking.show.model.Show;
import com.moviebooking.show.model.ShowSeat;
import com.moviebooking.show.repository.ShowRepository;
import com.moviebooking.show.repository.ShowSeatRepository;
import com.moviebooking.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.OptimisticLockException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookingService {
    private final BookingRepository bookingRepository;
    private final BookingSeatRepository bookingSeatRepository;
    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final PaymentRepository paymentRepository;
    private final DiscountCodeRepository discountCodeRepository;
    private final MockPaymentService mockPaymentService;
    private final DiscountService discountService;
    private final RefundService refundService;
    private final RefundPolicyRepository refundPolicyRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${seat.hold.duration-minutes:10}") private int holdDurationMinutes;

    @Retryable(retryFor = OptimisticLockException.class, maxAttempts = 3, backoff = @Backoff(delay = 50))
    @Transactional
    public HoldResponse holdSeats(HoldRequest req, User user) {
        Show show = showRepository.findById(req.getShowId())
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Show not found"));
        if (show.getStatus() != Show.ShowStatus.ACTIVE)
            throw new AppException(HttpStatus.BAD_REQUEST, "Show is not active");
        if (bookingRepository.existsByUserIdAndShowIdAndStatus(user.getId(), req.getShowId(), Booking.BookingStatus.PENDING))
            throw new AppException(HttpStatus.CONFLICT, "You already have a pending booking for this show");

        List<ShowSeat> seats = showSeatRepository.findByIdInAndShowId(req.getSeatIds(), req.getShowId());
        if (seats.size() != req.getSeatIds().size())
            throw new AppException(HttpStatus.BAD_REQUEST, "One or more seat IDs are invalid for this show");

        List<ShowSeat> unavailable = seats.stream()
            .filter(s -> s.getStatus() != ShowSeat.SeatStatus.AVAILABLE).toList();
        if (!unavailable.isEmpty())
            throw new AppException(HttpStatus.CONFLICT, "Seat(s) no longer available");

        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(holdDurationMinutes);
        seats.forEach(s -> {
            s.setStatus(ShowSeat.SeatStatus.HELD);
            s.setHeldByUser(user);
            s.setHoldExpiresAt(expiresAt);
        });
        showSeatRepository.saveAll(seats);

        BigDecimal total = seats.stream().map(ShowSeat::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
        Booking booking = new Booking();
        booking.setUser(user); booking.setShow(show);
        booking.setStatus(Booking.BookingStatus.PENDING);
        booking.setTotalAmount(total); booking.setCreatedAt(LocalDateTime.now());
        bookingRepository.save(booking);

        seats.forEach(s -> {
            BookingSeat bs = new BookingSeat();
            bs.setBooking(booking); bs.setShowSeat(s);
            bookingSeatRepository.save(bs);
        });
        return new HoldResponse(booking.getId(), req.getSeatIds(), expiresAt, total);
    }

    @Recover
    public HoldResponse recoverHold(OptimisticLockException ex, HoldRequest req, User user) {
        throw new AppException(HttpStatus.CONFLICT, "Seat(s) no longer available after retries");
    }

    @Transactional
    public BookingResponse confirmBooking(Long bookingId, ConfirmRequest req, User user) {
        Booking booking = bookingRepository.findByIdAndUserId(bookingId, user.getId())
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Booking not found"));
        if (booking.getStatus() != Booking.BookingStatus.PENDING)
            throw new AppException(HttpStatus.BAD_REQUEST, "Booking is not in PENDING state");

        List<ShowSeat> seats = bookingSeatRepository.findByBookingId(bookingId)
            .stream().map(BookingSeat::getShowSeat).toList();
        boolean anyExpired = seats.stream().anyMatch(s ->
            s.getHoldExpiresAt() != null && s.getHoldExpiresAt().isBefore(LocalDateTime.now()));
        if (anyExpired) {
            releaseSeats(seats);
            booking.setStatus(Booking.BookingStatus.CANCELLED);
            bookingRepository.save(booking);
            throw new AppException(HttpStatus.CONFLICT, "Hold has expired. Please start over.");
        }

        BigDecimal total = booking.getTotalAmount();
        if (req.getDiscountCode() != null && !req.getDiscountCode().isBlank()) {
            DiscountCode code = discountCodeRepository.findByCode(req.getDiscountCode())
                .orElseThrow(() -> new AppException(HttpStatus.BAD_REQUEST, "Invalid discount code"));
            int updated = discountCodeRepository.incrementUsedCount(code.getId());
            if (updated == 0)
                throw new AppException(HttpStatus.CONFLICT, "Discount code is exhausted");
            total = discountService.apply(code, total);
            booking.setDiscountCode(code);
            booking.setTotalAmount(total);
        }

        Payment payment = mockPaymentService.charge(booking, total);
        paymentRepository.save(payment);

        if (payment.getStatus() == Payment.PaymentStatus.SUCCESS) {
            seats.forEach(s -> s.setStatus(ShowSeat.SeatStatus.BOOKED));
            showSeatRepository.saveAll(seats);
            booking.setStatus(Booking.BookingStatus.CONFIRMED);
            bookingRepository.save(booking);
            eventPublisher.publishEvent(new BookingConfirmedEvent(booking));
        } else {
            releaseSeats(seats);
            booking.setStatus(Booking.BookingStatus.CANCELLED);
            bookingRepository.save(booking);
            eventPublisher.publishEvent(new BookingFailedEvent(booking));
            throw new AppException(HttpStatus.PAYMENT_REQUIRED, "Payment failed. Seats released.");
        }
        return BookingResponse.from(booking, payment);
    }

    @Transactional
    public BookingResponse cancelBooking(Long bookingId, User user) {
        Booking booking = bookingRepository.findByIdAndUserId(bookingId, user.getId())
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Booking not found"));
        if (booking.getStatus() != Booking.BookingStatus.CONFIRMED)
            throw new AppException(HttpStatus.BAD_REQUEST, "Only CONFIRMED bookings can be cancelled");

        Payment payment = paymentRepository.findByBookingId(bookingId)
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Payment record not found"));

        RefundPolicy policy = refundPolicyRepository.findByShowId(booking.getShow().getId()).orElse(null);
        BigDecimal refundAmount = refundService.computeRefund(policy, booking.getTotalAmount(),
            booking.getShow().getStartTime());

        mockPaymentService.refund(payment, refundAmount);
        paymentRepository.save(payment);

        List<ShowSeat> seats = bookingSeatRepository.findByBookingId(bookingId)
            .stream().map(BookingSeat::getShowSeat).toList();
        releaseSeats(seats);

        booking.setStatus(Booking.BookingStatus.CANCELLED);
        bookingRepository.save(booking);
        eventPublisher.publishEvent(new BookingCancelledEvent(booking));
        return BookingResponse.from(booking, payment);
    }

    public List<BookingResponse> getHistory(User user) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
            .map(b -> {
                Payment p = paymentRepository.findByBookingId(b.getId()).orElse(null);
                return BookingResponse.from(b, p);
            }).toList();
    }

    public BookingResponse getBooking(Long bookingId, User user) {
        Booking booking = bookingRepository.findByIdAndUserId(bookingId, user.getId())
            .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Booking not found"));
        Payment payment = paymentRepository.findByBookingId(bookingId).orElse(null);
        return BookingResponse.from(booking, payment);
    }

    private void releaseSeats(List<ShowSeat> seats) {
        seats.forEach(s -> {
            s.setStatus(ShowSeat.SeatStatus.AVAILABLE);
            s.setHeldByUser(null);
            s.setHoldExpiresAt(null);
        });
        showSeatRepository.saveAll(seats);
    }
}
