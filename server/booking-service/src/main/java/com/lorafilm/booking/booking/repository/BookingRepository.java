package com.lorafilm.booking.booking.repository;

import com.lorafilm.booking.booking.entity.Booking;
import com.lorafilm.booking.booking.enums.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long>, JpaSpecificationExecutor<Booking> {

    Optional<Booking> findByPublicIdAndIsDeletedFalse(String publicId);

    Optional<Booking> findByBookingCodeAndIsDeletedFalse(String bookingCode);

    Page<Booking> findByUserIdAndIsDeletedFalse(Long userId, Pageable pageable);

    Page<Booking> findByUserIdAndBookingStatusAndIsDeletedFalse(
            Long userId, BookingStatus bookingStatus, Pageable pageable);
}
