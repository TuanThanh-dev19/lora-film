package com.lorafilm.booking.booking.service.impl;

import com.lorafilm.booking.booking.dto.request.CancelBookingRequest;
import com.lorafilm.booking.booking.dto.request.CreateBookingRequest;
import com.lorafilm.booking.booking.dto.response.BookingDetailResponse;
import com.lorafilm.booking.booking.dto.response.BookingResponse;
import com.lorafilm.booking.booking.dto.response.BookingSummaryResponse;
import com.lorafilm.booking.booking.entity.Booking;
import com.lorafilm.booking.booking.enums.BookingStatus;
import com.lorafilm.booking.booking.mapper.BookingMapper;
import com.lorafilm.booking.booking.repository.BookingRepository;
import com.lorafilm.booking.booking.repository.BookingSpecification;
import com.lorafilm.booking.booking.service.BookingService;
import com.lorafilm.booking.common.exception.BookingNotFoundException;
import com.lorafilm.booking.common.exception.BusinessException;
import com.lorafilm.booking.common.exception.ForbiddenException;
import com.lorafilm.booking.common.exception.IntegrationException;
import com.lorafilm.booking.common.exception.UnauthorizedException;
import com.lorafilm.booking.common.response.PagedResponse;
import com.lorafilm.booking.common.util.BookingCodeGenerator;
import com.lorafilm.booking.common.util.UuidGenerator;
import com.lorafilm.booking.integration.showtime.ShowtimeBookingContext;
import com.lorafilm.booking.integration.showtime.ShowtimeQueryPort;
import com.lorafilm.booking.reservation.dto.ConvertReservationRequest;
import com.lorafilm.booking.reservation.entity.SeatReservation;
import com.lorafilm.booking.reservation.enums.SeatReservationStatus;
import com.lorafilm.booking.reservation.repository.SeatReservationRepository;
import com.lorafilm.booking.reservation.service.SeatReservationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class BookingServiceImpl implements BookingService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final String OPEN_FOR_BOOKING = "OPEN_FOR_BOOKING";
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "createdAt", "createdAt",
            "bookingCode", "bookingCode",
            "finalAmount", "finalAmount",
            "status", "bookingStatus",
            "expiresAt", "expiresAt");

    private final BookingRepository bookingRepository;
    private final SeatReservationRepository reservationRepository;
    private final SeatReservationService seatReservationService;
    private final ShowtimeQueryPort showtimeQueryPort;
    private final BookingCodeGenerator bookingCodeGenerator;
    private final BookingMapper bookingMapper;
    private final Clock clock;

    public BookingServiceImpl(BookingRepository bookingRepository,
                              SeatReservationRepository reservationRepository,
                              SeatReservationService seatReservationService,
                              ShowtimeQueryPort showtimeQueryPort,
                              BookingCodeGenerator bookingCodeGenerator,
                              BookingMapper bookingMapper,
                              Clock clock) {
        this.bookingRepository = bookingRepository;
        this.reservationRepository = reservationRepository;
        this.seatReservationService = seatReservationService;
        this.showtimeQueryPort = showtimeQueryPort;
        this.bookingCodeGenerator = bookingCodeGenerator;
        this.bookingMapper = bookingMapper;
        this.clock = clock;
    }

    @Override
    @Transactional
    public BookingResponse createBooking(Long authenticatedUserId, CreateBookingRequest request) {
        Long userId = requireAuthenticated(authenticatedUserId);
        if (request == null || request.getReservationIds() == null || request.getReservationIds().isEmpty()) {
            throw new BusinessException("INVALID_REQUEST", "Reservation IDs are required");
        }
        if (request.getReservationIds().size() > 8) {
            throw new BusinessException("INVALID_REQUEST", "A booking can contain at most 8 reservations");
        }
        if (request.getReservationIds().stream().anyMatch(id -> id == null || id.isBlank())) {
            throw new BusinessException("INVALID_REQUEST", "Reservation ID must not be blank");
        }

        List<String> publicIds = request.getReservationIds().stream().map(String::trim).toList();
        if (new HashSet<>(publicIds).size() != publicIds.size()) {
            throw new BusinessException("DUPLICATE_RESERVATION", "Reservation IDs must be unique");
        }

        List<SeatReservation> reservations = reservationRepository.findAllByPublicIdInForUpdate(publicIds);
        if (reservations.size() != publicIds.size()) {
            throw new BusinessException(
                    "RESERVATION_NOT_FOUND", "One or more reservations were not found", HttpStatus.NOT_FOUND);
        }

        Instant now = clock.instant();
        Long showtimeId = validateReservations(reservations, userId, now);
        List<Long> seatIds = reservations.stream().map(SeatReservation::getSeatId).toList();
        ShowtimeBookingContext context = showtimeQueryPort.getBookingContext(showtimeId, seatIds);
        validateShowtimeContext(context, showtimeId, seatIds, now);

        Booking booking = Booking.create(
                UuidGenerator.generateUuid().toString(),
                bookingCodeGenerator.generate(),
                userId,
                showtimeId,
                context.movieId(),
                context.cinemaId(),
                context.auditoriumId(),
                context.ticketAmount(),
                BigDecimal.ZERO,
                context.serviceFee(),
                BigDecimal.ZERO,
                context.promotionDiscount(),
                BigDecimal.ZERO,
                context.currency(),
                context.expiresAt());

        Booking saved = bookingRepository.saveAndFlush(booking);
        seatReservationService.convertReservations(new ConvertReservationRequest(
                saved.getId(), reservations.stream().map(SeatReservation::getId).toList()));
        return bookingMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public BookingDetailResponse cancelBooking(
            Long authenticatedUserId, String bookingPublicId, CancelBookingRequest request) {
        Booking booking = getActiveBooking(bookingPublicId);
        assertOwner(booking, requireAuthenticated(authenticatedUserId));
        CancelBookingRequest safeRequest = request == null ? new CancelBookingRequest() : request;
        booking.cancel(clock.instant(), safeRequest.getReasonCode(), safeRequest.getReasonDetail());
        return bookingMapper.toDetail(bookingRepository.save(booking));
    }

    @Override
    @Transactional(readOnly = true)
    public BookingDetailResponse findByPublicId(Long authenticatedUserId, String bookingPublicId) {
        Booking booking = getActiveBooking(bookingPublicId);
        assertOwner(booking, requireAuthenticated(authenticatedUserId));
        return bookingMapper.toDetail(booking);
    }

    @Override
    @Transactional(readOnly = true)
    public BookingDetailResponse findByCode(String bookingCode) {
        Booking booking = bookingRepository.findByBookingCodeAndIsDeletedFalse(bookingCode)
                .orElseThrow(() -> new BookingNotFoundException(bookingCode));
        return bookingMapper.toDetail(booking);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<BookingSummaryResponse> findByUser(
            Long authenticatedUserId,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size,
            String sort) {
        return search(requireAuthenticated(authenticatedUserId), status, fromDate, toDate, page, size, sort);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<BookingSummaryResponse> findAll(
            String status, LocalDate fromDate, LocalDate toDate, int page, int size, String sort) {
        return search(null, status, fromDate, toDate, page, size, sort);
    }

    @Override
    @Transactional
    public BookingDetailResponse confirmBooking(String bookingPublicId) {
        return changeStatus(bookingPublicId, BookingStatus.CONFIRMED);
    }

    @Override
    @Transactional
    public BookingDetailResponse expireBooking(String bookingPublicId) {
        return changeStatus(bookingPublicId, BookingStatus.EXPIRED);
    }

    @Override
    @Transactional
    public BookingDetailResponse completeBooking(String bookingPublicId) {
        return changeStatus(bookingPublicId, BookingStatus.COMPLETED);
    }

    @Override
    @Transactional
    public BookingDetailResponse refundBooking(String bookingPublicId) {
        return changeStatus(bookingPublicId, BookingStatus.REFUNDED);
    }

    @Override
    @Transactional
    public BookingDetailResponse changeStatus(String bookingPublicId, BookingStatus targetStatus) {
        Booking booking = getActiveBooking(bookingPublicId);
        Instant now = clock.instant();
        booking.changeStatus(targetStatus, now, null, null);
        return bookingMapper.toDetail(bookingRepository.save(booking));
    }

    private PagedResponse<BookingSummaryResponse> search(
            Long userId,
            String statusValue,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size,
            String sortValue) {
        validatePage(page, size);
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BusinessException("INVALID_DATE_RANGE", "fromDate must not be after toDate");
        }

        BookingStatus status = parseStatus(statusValue);
        ZoneId zone = clock.getZone();
        Instant from = fromDate == null ? null : fromDate.atStartOfDay(zone).toInstant();
        Instant toExclusive = toDate == null ? null : toDate.plusDays(1).atStartOfDay(zone).toInstant();
        Pageable pageable = PageRequest.of(page, size, parseSort(sortValue));

        Specification<Booking> specification = Specification.where(BookingSpecification.isNotDeleted())
                .and(BookingSpecification.hasUserId(userId))
                .and(BookingSpecification.hasStatus(status))
                .and(BookingSpecification.createdAtOnOrAfter(from))
                .and(BookingSpecification.createdAtBefore(toExclusive));
        Page<BookingSummaryResponse> result = bookingRepository.findAll(specification, pageable)
                .map(bookingMapper::toSummary);
        return new PagedResponse<>(
                result.getContent(), result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isLast());
    }

    private Long validateReservations(List<SeatReservation> reservations, Long userId, Instant now) {
        Long showtimeId = reservations.getFirst().getShowtimeId();
        for (SeatReservation reservation : reservations) {
            if (!userId.equals(reservation.getUserId())) {
                throw new ForbiddenException("One or more reservations do not belong to the current user");
            }
            if (!showtimeId.equals(reservation.getShowtimeId())) {
                throw new BusinessException(
                        "INVALID_RESERVATION", "All reservations must belong to the same showtime");
            }
            if (reservation.getStatus() != SeatReservationStatus.HELD) {
                throw new BusinessException(
                        "INVALID_RESERVATION", "Reservation is no longer active", HttpStatus.CONFLICT);
            }
            if (reservation.getExpiresAt() == null || !reservation.getExpiresAt().isAfter(now)) {
                throw new BusinessException(
                        "RESERVATION_EXPIRED", "Reservation has expired", HttpStatus.CONFLICT);
            }
        }
        return showtimeId;
    }

    private void validateShowtimeContext(
            ShowtimeBookingContext context, Long expectedShowtimeId, List<Long> expectedSeatIds, Instant now) {
        if (context == null || !expectedShowtimeId.equals(context.showtimeId())) {
            throw new BusinessException("INVALID_SHOWTIME", "Showtime context does not match the reservation");
        }
        if (!OPEN_FOR_BOOKING.equals(context.status())) {
            throw new BusinessException(
                    "SHOWTIME_NOT_OPEN_FOR_SALE", "Showtime is not open for sale", HttpStatus.CONFLICT);
        }
        if (context.endAt() == null || !context.endAt().isAfter(now)) {
            throw new BusinessException("SHOWTIME_ALREADY_ENDED", "Showtime has already ended", HttpStatus.CONFLICT);
        }
        if (context.expiresAt() == null || !context.expiresAt().isAfter(now)) {
            throw new IntegrationException("Movie Service returned an invalid payment deadline");
        }
        requirePositive(context.movieId(), "movieId");
        requirePositive(context.cinemaId(), "cinemaId");
        requirePositive(context.auditoriumId(), "auditoriumId");
        if (context.seatIds() == null
                || context.seatIds().stream().anyMatch(java.util.Objects::isNull)
                || new HashSet<>(context.seatIds()).size() != context.seatIds().size()
                || !Set.copyOf(context.seatIds()).equals(Set.copyOf(expectedSeatIds))) {
            throw new BusinessException("INVALID_RESERVATION", "Selected seats do not match the reservations");
        }
        validatePricing(context);
    }

    private void validatePricing(ShowtimeBookingContext context) {
        BigDecimal ticketAmount = nonNegative(context.ticketAmount(), "ticketAmount");
        BigDecimal serviceFee = nonNegative(context.serviceFee(), "serviceFee");
        BigDecimal discount = nonNegative(context.promotionDiscount(), "promotionDiscount");
        BigDecimal total = nonNegative(context.totalAmount(), "totalAmount");
        if (context.currency() == null || context.currency().isBlank()) {
            throw new IntegrationException("Movie Service returned an invalid currency");
        }
        BigDecimal calculated = ticketAmount.add(serviceFee).subtract(discount);
        if (calculated.signum() < 0 || calculated.compareTo(total) != 0) {
            throw new IntegrationException("Movie Service returned an inconsistent pricing total");
        }
    }

    private BigDecimal nonNegative(BigDecimal value, String field) {
        if (value == null || value.signum() < 0) {
            throw new IntegrationException("Movie Service returned invalid " + field);
        }
        return value;
    }

    private void requirePositive(Long value, String field) {
        if (value == null || value <= 0) {
            throw new IntegrationException("Movie Service returned invalid " + field);
        }
    }

    private Booking getActiveBooking(String publicId) {
        if (publicId == null || publicId.isBlank()) {
            throw new BookingNotFoundException("unknown");
        }
        return bookingRepository.findByPublicIdAndIsDeletedFalse(publicId)
                .orElseThrow(() -> new BookingNotFoundException(publicId));
    }

    private void assertOwner(Booking booking, Long userId) {
        if (!booking.isOwnedBy(userId)) {
            throw new ForbiddenException("You cannot access this booking");
        }
    }

    private Long requireAuthenticated(Long userId) {
        if (userId == null || userId <= 0) {
            throw new UnauthorizedException("Authentication is required");
        }
        return userId;
    }

    private BookingStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return BookingStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException("INVALID_BOOKING_STATUS", "Unknown booking status: " + value);
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(
                    "INVALID_PAGINATION", "page must be >= 0 and size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }

    private Sort parseSort(String value) {
        if (value == null || value.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        String[] parts = value.split(",", -1);
        if (parts.length > 2) {
            throw new BusinessException("INVALID_SORT", "Sort must use field,direction format");
        }
        String property = SORT_FIELDS.get(parts[0].trim());
        if (property == null) {
            throw new BusinessException("INVALID_SORT", "Unsupported sort field: " + parts[0]);
        }
        try {
            Sort.Direction direction = parts.length == 1 || parts[1].isBlank()
                    ? Sort.Direction.ASC
                    : Sort.Direction.fromString(parts[1].trim());
            return Sort.by(direction, property);
        } catch (IllegalArgumentException exception) {
            throw new BusinessException("INVALID_SORT", "Sort direction must be asc or desc");
        }
    }
}
