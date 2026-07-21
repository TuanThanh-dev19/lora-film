package com.lorafilm.booking.booking.entity;

import com.lorafilm.booking.booking.enums.BookingStatus;
import com.lorafilm.booking.booking.enums.PaymentStatus;
import com.lorafilm.booking.common.exception.InvalidBookingStatusException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookingTest {

    private static final Instant DEADLINE = Instant.parse("2026-07-20T10:00:00Z");
    private static final Instant AFTER_DEADLINE = DEADLINE.plusSeconds(1);

    @Test
    void newBookingHasServerControlledInitialStateAndCalculatedAmount() {
        Booking booking = newBooking();

        assertThat(booking.getBookingStatus()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(booking.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(booking.getFinalAmount()).isEqualByComparingTo("105000");
    }

    @ParameterizedTest
    @MethodSource("transitionMatrix")
    void enforcesCompleteTransitionMatrix(
            BookingStatus source, BookingStatus target, boolean allowed) {
        Booking booking = bookingInStatus(source);

        if (allowed) {
            booking.changeStatus(target, AFTER_DEADLINE, "USER_CANCEL", "Changed in test");
            assertThat(booking.getBookingStatus()).isEqualTo(target);
            assertTimestamp(booking, target);
        } else {
            assertThatThrownBy(() -> booking.changeStatus(
                    target, AFTER_DEADLINE, "USER_CANCEL", "Changed in test"))
                    .isInstanceOf(InvalidBookingStatusException.class);
        }
    }

    @Test
    void cancelStoresReasonAndTimestamp() {
        Booking booking = newBooking();

        booking.cancel(AFTER_DEADLINE, " USER_CANCEL ", " Changed mind ");

        assertThat(booking.getCancelledAt()).isEqualTo(AFTER_DEADLINE);
        assertThat(booking.getCancelReasonCode()).isEqualTo("USER_CANCEL");
        assertThat(booking.getCancelReasonDetail()).isEqualTo("Changed mind");
    }

    @Test
    void expireBeforeDeadlineIsRejectedButAtDeadlineSucceeds() {
        Booking booking = newBooking();
        assertThatThrownBy(() -> booking.expire(DEADLINE.minusMillis(1)))
                .isInstanceOf(InvalidBookingStatusException.class)
                .hasMessageContaining("deadline");

        booking.expire(DEADLINE);

        assertThat(booking.getBookingStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(booking.getExpiredAt()).isEqualTo(DEADLINE);
    }

    @Test
    void terminalStatesCannotTransitionFurther() {
        Set<BookingStatus> terminalStates = EnumSet.of(
                BookingStatus.COMPLETED, BookingStatus.CANCELLED,
                BookingStatus.EXPIRED, BookingStatus.REFUNDED);

        terminalStates.forEach(status -> {
            Booking booking = bookingInStatus(status);
            assertThat(booking.isTerminal()).isTrue();
            assertThatThrownBy(() -> booking.confirm(AFTER_DEADLINE.plusSeconds(10)))
                    .isInstanceOf(InvalidBookingStatusException.class);
        });
    }

    @Test
    void softDeletedBookingCannotBeCancelled() {
        Booking booking = newBooking();
        booking.setIsDeleted(true);

        assertThatThrownBy(() -> booking.cancel(AFTER_DEADLINE, "USER_CANCEL", null))
                .isInstanceOf(InvalidBookingStatusException.class)
                .hasMessageContaining("Soft-deleted");
    }

    @Test
    void negativeAmountsAndNegativeCalculatedTotalAreRejected() {
        assertThatThrownBy(() -> bookingWithAmounts(new BigDecimal("-1"), BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ticket amount");
        assertThatThrownBy(() -> bookingWithAmounts(BigDecimal.TEN, new BigDecimal("11")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Final amount");
    }

    private static Stream<Arguments> transitionMatrix() {
        return Stream.of(BookingStatus.values())
                .flatMap(source -> Stream.of(BookingStatus.values())
                        .map(target -> Arguments.of(source, target, isAllowed(source, target))));
    }

    private static boolean isAllowed(BookingStatus source, BookingStatus target) {
        return switch (source) {
            case PENDING_PAYMENT -> Set.of(
                    BookingStatus.CONFIRMED, BookingStatus.CANCELLED, BookingStatus.EXPIRED).contains(target);
            case CONFIRMED -> Set.of(BookingStatus.COMPLETED, BookingStatus.REFUNDED).contains(target);
            default -> false;
        };
    }

    private static Booking bookingInStatus(BookingStatus status) {
        Booking booking = newBooking();
        switch (status) {
            case PENDING_PAYMENT -> { }
            case CONFIRMED -> booking.confirm(DEADLINE.minusSeconds(10));
            case COMPLETED -> {
                booking.confirm(DEADLINE.minusSeconds(10));
                booking.complete(DEADLINE.minusSeconds(5));
            }
            case CANCELLED -> booking.cancel(DEADLINE.minusSeconds(5), "USER_CANCEL", null);
            case EXPIRED -> booking.expire(DEADLINE);
            case REFUNDED -> {
                booking.confirm(DEADLINE.minusSeconds(10));
                booking.refund(DEADLINE.minusSeconds(5));
            }
        }
        return booking;
    }

    private static void assertTimestamp(Booking booking, BookingStatus target) {
        switch (target) {
            case CONFIRMED -> assertThat(booking.getConfirmedAt()).isEqualTo(AFTER_DEADLINE);
            case COMPLETED -> assertThat(booking.getCompletedAt()).isEqualTo(AFTER_DEADLINE);
            case CANCELLED -> assertThat(booking.getCancelledAt()).isEqualTo(AFTER_DEADLINE);
            case EXPIRED -> assertThat(booking.getExpiredAt()).isEqualTo(AFTER_DEADLINE);
            case REFUNDED -> assertThat(booking.getRefundedAt()).isEqualTo(AFTER_DEADLINE);
            case PENDING_PAYMENT -> throw new AssertionError("PENDING_PAYMENT is never a valid transition target");
        }
    }

    private static Booking newBooking() {
        return Booking.create(
                "00000000-0000-0000-0000-000000000001", "LORAFILM-20260720-000001",
                1L, 2L, 3L, 4L, 5L,
                new BigDecimal("100000"), BigDecimal.ZERO, new BigDecimal("10000"), BigDecimal.ZERO,
                new BigDecimal("5000"), BigDecimal.ZERO, "VND", DEADLINE);
    }

    private static Booking bookingWithAmounts(BigDecimal tickets, BigDecimal discount) {
        return Booking.create(
                "00000000-0000-0000-0000-000000000001", "LORAFILM-20260720-000001",
                1L, 2L, 3L, 4L, 5L,
                tickets, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                discount, BigDecimal.ZERO, "VND", DEADLINE);
    }
}
