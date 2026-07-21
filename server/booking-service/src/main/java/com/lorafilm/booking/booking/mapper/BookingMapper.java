package com.lorafilm.booking.booking.mapper;

import com.lorafilm.booking.booking.dto.response.BookingDetailResponse;
import com.lorafilm.booking.booking.dto.response.BookingResponse;
import com.lorafilm.booking.booking.dto.response.BookingSummaryResponse;
import com.lorafilm.booking.booking.entity.Booking;
import org.springframework.stereotype.Component;

@Component
public class BookingMapper {

    public BookingResponse toResponse(Booking booking) {
        BookingResponse response = new BookingResponse();
        response.setBookingId(booking.getPublicId());
        response.setBookingCode(booking.getBookingCode());
        response.setShowtimeId(booking.getShowtimeId());
        response.setFinalAmount(booking.getFinalAmount());
        response.setCurrency(booking.getCurrency());
        response.setBookingStatus(booking.getBookingStatus());
        response.setPaymentStatus(booking.getPaymentStatus());
        response.setExpiresAt(booking.getExpiresAt());
        response.setCreatedAt(booking.getCreatedAt());
        return response;
    }

    public BookingSummaryResponse toSummary(Booking booking) {
        BookingSummaryResponse response = new BookingSummaryResponse();
        response.setBookingId(booking.getPublicId());
        response.setBookingCode(booking.getBookingCode());
        response.setShowtimeId(booking.getShowtimeId());
        response.setFinalAmount(booking.getFinalAmount());
        response.setCurrency(booking.getCurrency());
        response.setBookingStatus(booking.getBookingStatus());
        response.setExpiresAt(booking.getExpiresAt());
        response.setCreatedAt(booking.getCreatedAt());
        return response;
    }

    public BookingDetailResponse toDetail(Booking booking) {
        BookingDetailResponse response = new BookingDetailResponse();
        response.setBookingId(booking.getPublicId());
        response.setBookingCode(booking.getBookingCode());
        response.setShowtimeId(booking.getShowtimeId());
        response.setTicketAmount(booking.getTicketAmount());
        response.setFoodAmount(booking.getFoodAmount());
        response.setServiceFee(booking.getServiceFee());
        response.setTaxAmount(booking.getTaxAmount());
        response.setPromotionDiscount(booking.getPromotionDiscount());
        response.setVoucherDiscount(booking.getVoucherDiscount());
        response.setFinalAmount(booking.getFinalAmount());
        response.setCurrency(booking.getCurrency());
        response.setBookingStatus(booking.getBookingStatus());
        response.setPaymentStatus(booking.getPaymentStatus());
        response.setExpiresAt(booking.getExpiresAt());
        response.setConfirmedAt(booking.getConfirmedAt());
        response.setCompletedAt(booking.getCompletedAt());
        response.setCancelledAt(booking.getCancelledAt());
        response.setExpiredAt(booking.getExpiredAt());
        response.setRefundedAt(booking.getRefundedAt());
        response.setCancelReasonCode(booking.getCancelReasonCode());
        response.setCancelReasonDetail(booking.getCancelReasonDetail());
        response.setNote(booking.getNote());
        response.setCreatedAt(booking.getCreatedAt());
        response.setUpdatedAt(booking.getUpdatedAt());
        return response;
    }
}
