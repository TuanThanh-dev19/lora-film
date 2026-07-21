package com.lorafilm.booking.booking.repository;

import com.lorafilm.booking.booking.entity.Booking;
import com.lorafilm.booking.booking.enums.BookingStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;

public class BookingSpecification {

    public static Specification<Booking> hasUserId(Long userId) {
        return (root, query, cb) -> userId == null ? null : cb.equal(root.get("userId"), userId);
    }

    public static Specification<Booking> hasStatus(BookingStatus status) {
        return (root, query, cb) -> status == null ? null : cb.equal(root.get("bookingStatus"), status);
    }

    public static Specification<Booking> isNotDeleted() {
        return (root, query, cb) -> cb.isFalse(root.get("isDeleted"));
    }

    public static Specification<Booking> createdAtOnOrAfter(Instant fromInclusive) {
        return (root, query, cb) -> fromInclusive == null
                ? null
                : cb.greaterThanOrEqualTo(root.get("createdAt"), fromInclusive);
    }

    public static Specification<Booking> createdAtBefore(Instant toExclusive) {
        return (root, query, cb) -> toExclusive == null
                ? null
                : cb.lessThan(root.get("createdAt"), toExclusive);
    }

    private BookingSpecification() {
    }
}
