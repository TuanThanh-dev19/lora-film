package com.lorafilm.booking.booking.service;

import com.lorafilm.booking.booking.dto.request.CancelBookingRequest;
import com.lorafilm.booking.booking.dto.request.CreateBookingRequest;
import com.lorafilm.booking.booking.dto.response.BookingDetailResponse;
import com.lorafilm.booking.booking.dto.response.BookingResponse;
import com.lorafilm.booking.booking.dto.response.BookingSummaryResponse;
import com.lorafilm.booking.booking.enums.BookingStatus;
import com.lorafilm.booking.common.response.PagedResponse;

import java.time.LocalDate;

public interface BookingService {

    BookingResponse createBooking(Long authenticatedUserId, CreateBookingRequest request);

    BookingDetailResponse cancelBooking(
            Long authenticatedUserId, String bookingPublicId, CancelBookingRequest request);

    BookingDetailResponse findByPublicId(Long authenticatedUserId, String bookingPublicId);

    BookingDetailResponse findByCode(String bookingCode);

    PagedResponse<BookingSummaryResponse> findByUser(
            Long authenticatedUserId,
            String status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size,
            String sort);

    PagedResponse<BookingSummaryResponse> findAll(
            String status, LocalDate fromDate, LocalDate toDate, int page, int size, String sort);

    BookingDetailResponse confirmBooking(String bookingPublicId);

    BookingDetailResponse expireBooking(String bookingPublicId);

    BookingDetailResponse completeBooking(String bookingPublicId);

    BookingDetailResponse refundBooking(String bookingPublicId);

    BookingDetailResponse changeStatus(String bookingPublicId, BookingStatus targetStatus);
}
