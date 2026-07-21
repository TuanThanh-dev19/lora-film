package com.lorafilm.booking.booking.entity;

import com.lorafilm.booking.booking.enums.BookingStatus;
import com.lorafilm.booking.booking.enums.PaymentStatus;
import com.lorafilm.booking.common.entity.FullAuditableEntity;
import com.lorafilm.booking.common.exception.InvalidBookingStatusException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Entity
@Table(name = "bookings")
public class Booking extends FullAuditableEntity {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final Map<BookingStatus, Set<BookingStatus>> ALLOWED_TRANSITIONS = Map.of(
            BookingStatus.PENDING_PAYMENT, EnumSet.of(
                    BookingStatus.CONFIRMED, BookingStatus.CANCELLED, BookingStatus.EXPIRED),
            BookingStatus.CONFIRMED, EnumSet.of(BookingStatus.COMPLETED, BookingStatus.REFUNDED),
            BookingStatus.COMPLETED, EnumSet.noneOf(BookingStatus.class),
            BookingStatus.CANCELLED, EnumSet.noneOf(BookingStatus.class),
            BookingStatus.EXPIRED, EnumSet.noneOf(BookingStatus.class),
            BookingStatus.REFUNDED, EnumSet.noneOf(BookingStatus.class));

    @Column(name = "booking_code", length = 50, nullable = false, unique = true)
    private String bookingCode;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "showtime_id", nullable = false)
    private Long showtimeId;

    @Column(name = "movie_id", nullable = false)
    private Long movieId;

    @Column(name = "cinema_id", nullable = false)
    private Long cinemaId;

    @Column(name = "auditorium_id", nullable = false)
    private Long auditoriumId;

    @Column(name = "ticket_amount", precision = 12, scale = 2, nullable = false)
    private BigDecimal ticketAmount = ZERO;

    @Column(name = "food_amount", precision = 12, scale = 2, nullable = false)
    private BigDecimal foodAmount = ZERO;

    @Column(name = "service_fee", precision = 12, scale = 2, nullable = false)
    private BigDecimal serviceFee = ZERO;

    @Column(name = "tax_amount", precision = 12, scale = 2, nullable = false)
    private BigDecimal taxAmount = ZERO;

    @Column(name = "promotion_discount", precision = 12, scale = 2, nullable = false)
    private BigDecimal promotionDiscount = ZERO;

    @Column(name = "voucher_discount", precision = 12, scale = 2, nullable = false)
    private BigDecimal voucherDiscount = ZERO;

    @Column(name = "final_amount", precision = 12, scale = 2, nullable = false)
    private BigDecimal finalAmount;

    @Column(name = "currency", length = 10, nullable = false)
    private String currency = "VND";

    @Enumerated(EnumType.STRING)
    @Column(name = "booking_status", nullable = false)
    private BookingStatus bookingStatus = BookingStatus.PENDING_PAYMENT;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(name = "payment_method_snapshot", length = 50)
    private String paymentMethodSnapshot;

    @Column(name = "payment_provider", length = 50)
    private String paymentProvider;

    @Column(name = "payment_reference", length = 100)
    private String paymentReference;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "expired_at")
    private Instant expiredAt;

    @Column(name = "refunded_at")
    private Instant refundedAt;

    @Column(name = "cancel_reason_code", length = 50)
    private String cancelReasonCode;

    @Column(name = "cancel_reason_detail", columnDefinition = "TEXT")
    private String cancelReasonDetail;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    protected Booking() {
    }

    public static Booking create(String publicId,
            String bookingCode,
            Long userId,
            Long showtimeId,
            Long movieId,
            Long cinemaId,
            Long auditoriumId,
            BigDecimal ticketAmount,
            BigDecimal foodAmount,
            BigDecimal serviceFee,
            BigDecimal taxAmount,
            BigDecimal promotionDiscount,
            BigDecimal voucherDiscount,
            String currency,
            Instant expiresAt) {
        requireText(publicId, "Public ID");
        requireText(bookingCode, "Booking code");
        requirePositive(userId, "User ID");
        requirePositive(showtimeId, "Showtime ID");
        requirePositive(movieId, "Movie ID");
        requirePositive(cinemaId, "Cinema ID");
        requirePositive(auditoriumId, "Auditorium ID");
        Objects.requireNonNull(expiresAt, "Expiry time is required");

        Booking booking = new Booking();
        booking.setPublicId(publicId);
        booking.bookingCode = bookingCode;
        booking.userId = userId;
        booking.showtimeId = showtimeId;
        booking.movieId = movieId;
        booking.cinemaId = cinemaId;
        booking.auditoriumId = auditoriumId;
        booking.ticketAmount = requireNonNegative(ticketAmount, "Ticket amount");
        booking.foodAmount = requireNonNegative(foodAmount, "Food amount");
        booking.serviceFee = requireNonNegative(serviceFee, "Service fee");
        booking.taxAmount = requireNonNegative(taxAmount, "Tax amount");
        booking.promotionDiscount = requireNonNegative(promotionDiscount, "Promotion discount");
        booking.voucherDiscount = requireNonNegative(voucherDiscount, "Voucher discount");
        booking.finalAmount = calculateFinalAmount(
                booking.ticketAmount, booking.foodAmount, booking.serviceFee, booking.taxAmount,
                booking.promotionDiscount, booking.voucherDiscount);
        booking.currency = requireText(currency, "Currency");
        booking.expiresAt = expiresAt;
        booking.bookingStatus = BookingStatus.PENDING_PAYMENT;
        booking.paymentStatus = PaymentStatus.PENDING;
        return booking;
    }

    public void confirm(Instant occurredAt) {
        transitionTo(BookingStatus.CONFIRMED, occurredAt);
        confirmedAt = occurredAt;
    }

    public void cancel(Instant occurredAt, String reasonCode, String reasonDetail) {
        transitionTo(BookingStatus.CANCELLED, occurredAt);
        cancelledAt = occurredAt;
        cancelReasonCode = normalize(reasonCode);
        cancelReasonDetail = normalize(reasonDetail);
    }

    public void expire(Instant occurredAt) {
        Objects.requireNonNull(occurredAt, "Transition time is required");
        if (occurredAt.isBefore(expiresAt)) {
            throw new InvalidBookingStatusException("Booking payment deadline has not been reached");
        }
        transitionTo(BookingStatus.EXPIRED, occurredAt);
        expiredAt = occurredAt;
    }

    public void complete(Instant occurredAt) {
        transitionTo(BookingStatus.COMPLETED, occurredAt);
        completedAt = occurredAt;
    }

    public void refund(Instant occurredAt) {
        transitionTo(BookingStatus.REFUNDED, occurredAt);
        refundedAt = occurredAt;
    }

    public void changeStatus(
            BookingStatus target, Instant occurredAt, String reasonCode, String reasonDetail) {
        Objects.requireNonNull(target, "Target status is required");
        switch (target) {
            case CONFIRMED -> confirm(occurredAt);
            case COMPLETED -> complete(occurredAt);
            case CANCELLED -> cancel(occurredAt, reasonCode, reasonDetail);
            case EXPIRED -> expire(occurredAt);
            case REFUNDED -> refund(occurredAt);
            case PENDING_PAYMENT -> throw new InvalidBookingStatusException(
                    "Booking cannot transition back to PENDING_PAYMENT");
        }
    }

    public boolean isOwnedBy(Long candidateUserId) {
        return candidateUserId != null && candidateUserId.equals(userId);
    }

    public boolean isDeleted() {
        return Boolean.TRUE.equals(getIsDeleted());
    }

    public boolean isTerminal() {
        return ALLOWED_TRANSITIONS.getOrDefault(bookingStatus, Set.of()).isEmpty();
    }

    private void transitionTo(BookingStatus target, Instant occurredAt) {
        Objects.requireNonNull(target, "Target status is required");
        Objects.requireNonNull(occurredAt, "Transition time is required");
        if (isDeleted()) {
            throw new InvalidBookingStatusException("Soft-deleted booking cannot change status");
        }
        if (!ALLOWED_TRANSITIONS.getOrDefault(bookingStatus, Set.of()).contains(target)) {
            throw new InvalidBookingStatusException(
                    "Transition from " + bookingStatus + " to " + target + " is not allowed");
        }
        bookingStatus = target;
    }

    private static BigDecimal calculateFinalAmount(BigDecimal tickets,
            BigDecimal food,
            BigDecimal fee,
            BigDecimal tax,
            BigDecimal promotion,
            BigDecimal voucher) {
        BigDecimal result = tickets.add(food).add(fee).add(tax).subtract(promotion).subtract(voucher);
        if (result.signum() < 0) {
            throw new IllegalArgumentException("Final amount cannot be negative");
        }
        return result;
    }

    private static BigDecimal requireNonNegative(BigDecimal value, String field) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException(field + " must be non-negative");
        }
        return value;
    }

    private static Long requirePositive(Long value, String field) {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException(field + " must be positive");
        }
        return value;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getShowtimeId() {
        return showtimeId;
    }

    public Long getMovieId() {
        return movieId;
    }

    public Long getCinemaId() {
        return cinemaId;
    }

    public Long getAuditoriumId() {
        return auditoriumId;
    }

    public BigDecimal getTicketAmount() {
        return ticketAmount;
    }

    public BigDecimal getFoodAmount() {
        return foodAmount;
    }

    public BigDecimal getServiceFee() {
        return serviceFee;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public BigDecimal getPromotionDiscount() {
        return promotionDiscount;
    }

    public BigDecimal getVoucherDiscount() {
        return voucherDiscount;
    }

    public BigDecimal getFinalAmount() {
        return finalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public BookingStatus getBookingStatus() {
        return bookingStatus;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public String getPaymentMethodSnapshot() {
        return paymentMethodSnapshot;
    }

    public String getPaymentProvider() {
        return paymentProvider;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public Instant getExpiredAt() {
        return expiredAt;
    }

    public Instant getRefundedAt() {
        return refundedAt;
    }

    public String getCancelReasonCode() {
        return cancelReasonCode;
    }

    public String getCancelReasonDetail() {
        return cancelReasonDetail;
    }

    public String getNote() {
        return note;
    }
}
