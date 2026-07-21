package com.lorafilm.booking.booking.service;

import com.lorafilm.booking.booking.dto.request.CancelBookingRequest;
import com.lorafilm.booking.booking.dto.request.CreateBookingRequest;
import com.lorafilm.booking.booking.dto.response.BookingResponse;
import com.lorafilm.booking.booking.entity.Booking;
import com.lorafilm.booking.booking.enums.BookingStatus;
import com.lorafilm.booking.booking.mapper.BookingMapper;
import com.lorafilm.booking.booking.repository.BookingRepository;
import com.lorafilm.booking.booking.service.impl.BookingServiceImpl;
import com.lorafilm.booking.common.exception.BookingNotFoundException;
import com.lorafilm.booking.common.exception.BusinessException;
import com.lorafilm.booking.common.exception.ForbiddenException;
import com.lorafilm.booking.common.util.BookingCodeGenerator;
import com.lorafilm.booking.integration.showtime.ShowtimeBookingContext;
import com.lorafilm.booking.integration.showtime.ShowtimeQueryPort;
import com.lorafilm.booking.reservation.dto.ConvertReservationRequest;
import com.lorafilm.booking.reservation.entity.SeatReservation;
import com.lorafilm.booking.reservation.enums.SeatReservationStatus;
import com.lorafilm.booking.reservation.repository.SeatReservationRepository;
import com.lorafilm.booking.reservation.service.SeatReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-07-20T10:00:00Z");

    @Mock private BookingRepository bookingRepository;
    @Mock private SeatReservationRepository reservationRepository;
    @Mock private SeatReservationService seatReservationService;
    @Mock private ShowtimeQueryPort showtimeQueryPort;
    @Mock private BookingCodeGenerator bookingCodeGenerator;

    private BookingService bookingService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneId.of("Asia/Ho_Chi_Minh"));
        bookingService = new BookingServiceImpl(
                bookingRepository,
                reservationRepository,
                seatReservationService,
                showtimeQueryPort,
                bookingCodeGenerator,
                new BookingMapper(),
                clock);
    }

    @Test
    void createsBookingUsingAuthenticatedUserAndServerGeneratedValues() {
        SeatReservation first = reservation(101L, "reservation-1", 10L, 501L, 15L, NOW.plusSeconds(300));
        SeatReservation second = reservation(102L, "reservation-2", 10L, 502L, 15L, NOW.plusSeconds(300));
        when(reservationRepository.findAllByPublicIdInForUpdate(List.of("reservation-1", "reservation-2")))
                .thenReturn(List.of(first, second));
        when(showtimeQueryPort.getBookingContext(10L, List.of(501L, 502L))).thenReturn(validContext());
        when(bookingCodeGenerator.generate()).thenReturn("LORAFILM-20260720-000001");
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(invocation -> {
            Booking booking = invocation.getArgument(0);
            booking.setId(1001L);
            booking.setCreatedAt(NOW);
            return booking;
        });

        BookingResponse response = bookingService.createBooking(
                15L, new CreateBookingRequest(List.of("reservation-1", "reservation-2")));

        assertThat(response.getBookingId()).isNotBlank();
        assertThat(response.getBookingCode()).isEqualTo("LORAFILM-20260720-000001");
        assertThat(response.getBookingStatus()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(response.getFinalAmount()).isEqualByComparingTo("205000");

        ArgumentCaptor<Booking> bookingCaptor = ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).saveAndFlush(bookingCaptor.capture());
        assertThat(bookingCaptor.getValue().getUserId()).isEqualTo(15L);
        assertThat(bookingCaptor.getValue().getMovieId()).isEqualTo(20L);
        ArgumentCaptor<ConvertReservationRequest> conversionCaptor =
                ArgumentCaptor.forClass(ConvertReservationRequest.class);
        verify(seatReservationService).convertReservations(conversionCaptor.capture());
        assertThat(conversionCaptor.getValue().getBookingId()).isEqualTo(1001L);
        assertThat(conversionCaptor.getValue().getReservationIds()).containsExactly(101L, 102L);
    }

    @Test
    void rejectsExpiredReservationBeforeCallingMovieService() {
        SeatReservation expired = reservation(101L, "reservation-1", 10L, 501L, 15L, NOW);
        when(reservationRepository.findAllByPublicIdInForUpdate(List.of("reservation-1")))
                .thenReturn(List.of(expired));

        assertThatThrownBy(() -> bookingService.createBooking(
                15L, new CreateBookingRequest(List.of("reservation-1"))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("expired");
        verify(showtimeQueryPort, never()).getBookingContext(any(), any());
    }

    @Test
    void rejectsShowtimeThatIsNotOpenForSale() {
        SeatReservation reservation = reservation(101L, "reservation-1", 10L, 501L, 15L, NOW.plusSeconds(300));
        when(reservationRepository.findAllByPublicIdInForUpdate(List.of("reservation-1")))
                .thenReturn(List.of(reservation));
        ShowtimeBookingContext invalid = new ShowtimeBookingContext(
                10L, 20L, 30L, 40L, "CLOSED", NOW.plusSeconds(60), NOW.plusSeconds(7200),
                List.of(501L), new BigDecimal("100000"), BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("100000"), "VND", NOW.plusSeconds(900));
        when(showtimeQueryPort.getBookingContext(10L, List.of(501L))).thenReturn(invalid);

        assertThatThrownBy(() -> bookingService.createBooking(
                15L, new CreateBookingRequest(List.of("reservation-1"))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not open");
        verify(bookingRepository, never()).saveAndFlush(any());
    }

    @Test
    void nonOwnerCannotReadOrCancelBooking() {
        Booking booking = pendingBooking(15L);
        when(bookingRepository.findByPublicIdAndIsDeletedFalse("booking-public-id"))
                .thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.findByPublicId(99L, "booking-public-id"))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> bookingService.cancelBooking(
                99L, "booking-public-id", new CancelBookingRequest()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void onlyPendingBookingCanBeCancelledAndReasonIsPreserved() {
        Booking booking = pendingBooking(15L);
        when(bookingRepository.findByPublicIdAndIsDeletedFalse("booking-public-id"))
                .thenReturn(Optional.of(booking));
        when(bookingRepository.save(booking)).thenReturn(booking);

        var response = bookingService.cancelBooking(
                15L, "booking-public-id", new CancelBookingRequest("USER_CANCEL", "Changed mind"));

        assertThat(response.getBookingStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(response.getCancelReasonCode()).isEqualTo("USER_CANCEL");
        assertThat(response.getCancelledAt()).isEqualTo(NOW);

        assertThatThrownBy(() -> bookingService.cancelBooking(
                15L, "booking-public-id", new CancelBookingRequest()))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void softDeletedOrMissingBookingIsNotReturned() {
        when(bookingRepository.findByPublicIdAndIsDeletedFalse("deleted-booking"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.findByPublicId(15L, "deleted-booking"))
                .isInstanceOf(BookingNotFoundException.class);
    }

    @Test
    void validatesListPaginationDateStatusAndSortBeforeQueryingRepository() {
        assertThatThrownBy(() -> bookingService.findByUser(
                15L, null, null, null, -1, 10, "createdAt,desc"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("page");
        assertThatThrownBy(() -> bookingService.findByUser(
                15L, null, null, null, 0, 51, "createdAt,desc"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("size");
        assertThatThrownBy(() -> bookingService.findByUser(
                15L, null, java.time.LocalDate.of(2026, 7, 21),
                java.time.LocalDate.of(2026, 7, 20), 0, 10, "createdAt,desc"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("fromDate");
        assertThatThrownBy(() -> bookingService.findByUser(
                15L, "UNKNOWN", null, null, 0, 10, "createdAt,desc"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Unknown booking status");
        assertThatThrownBy(() -> bookingService.findByUser(
                15L, null, null, null, 0, 10, "userId,asc"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Unsupported sort field");
        verify(bookingRepository, never()).findAll(
                any(org.springframework.data.jpa.domain.Specification.class),
                any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void listUsesDatabaseSpecificationPaginationAndAllowlistedSort() {
        Booking booking = pendingBooking(15L);
        booking.confirm(NOW);
        when(bookingRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(booking), PageRequest.of(1, 5), 8));

        var response = bookingService.findByUser(
                15L,
                "CONFIRMED",
                java.time.LocalDate.of(2026, 7, 1),
                java.time.LocalDate.of(2026, 7, 31),
                1,
                5,
                "finalAmount,asc");

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().getFirst().getBookingId()).isEqualTo("booking-public-id");
        assertThat(response.getPage()).isEqualTo(1);
        assertThat(response.getSize()).isEqualTo(5);
        assertThat(response.getTotalElements()).isEqualTo(6);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(bookingRepository).findAll(any(Specification.class), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageableCaptor.getValue().getSort().getOrderFor("finalAmount").isAscending()).isTrue();
    }

    private static SeatReservation reservation(
            Long id, String publicId, Long showtimeId, Long seatId, Long userId, Instant expiresAt) {
        SeatReservation reservation = new SeatReservation();
        reservation.setId(id);
        reservation.setPublicId(publicId);
        reservation.setShowtimeId(showtimeId);
        reservation.setSeatId(seatId);
        reservation.setUserId(userId);
        reservation.setStatus(SeatReservationStatus.HELD);
        reservation.setExpiresAt(expiresAt);
        return reservation;
    }

    private static ShowtimeBookingContext validContext() {
        return new ShowtimeBookingContext(
                10L, 20L, 30L, 40L, "OPEN_FOR_BOOKING", NOW.plusSeconds(60), NOW.plusSeconds(7200),
                List.of(501L, 502L), new BigDecimal("200000"), new BigDecimal("5000"),
                new BigDecimal("10000"), new BigDecimal("205000"), "VND", NOW.plusSeconds(900));
    }

    private static Booking pendingBooking(Long userId) {
        Booking booking = Booking.create(
                "booking-public-id", "LORAFILM-20260720-000001", userId,
                10L, 20L, 30L, 40L, new BigDecimal("100000"), BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                "VND", NOW.plusSeconds(900));
        booking.setCreatedAt(NOW);
        return booking;
    }
}
