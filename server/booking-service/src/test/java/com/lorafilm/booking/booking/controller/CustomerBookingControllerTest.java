package com.lorafilm.booking.booking.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lorafilm.booking.booking.dto.request.CancelBookingRequest;
import com.lorafilm.booking.booking.dto.request.CreateBookingRequest;
import com.lorafilm.booking.booking.dto.response.BookingDetailResponse;
import com.lorafilm.booking.booking.dto.response.BookingResponse;
import com.lorafilm.booking.booking.dto.response.BookingSummaryResponse;
import com.lorafilm.booking.booking.enums.BookingStatus;
import com.lorafilm.booking.booking.enums.PaymentStatus;
import com.lorafilm.booking.booking.service.BookingService;
import com.lorafilm.booking.common.exception.BookingNotFoundException;
import com.lorafilm.booking.common.exception.ForbiddenException;
import com.lorafilm.booking.common.exception.GlobalExceptionHandler;
import com.lorafilm.booking.common.exception.InvalidBookingStatusException;
import com.lorafilm.booking.common.response.PagedResponse;
import com.lorafilm.booking.security.service.SecurityContextService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CustomerBookingControllerTest {

    @Mock private BookingService bookingService;
    @Mock private SecurityContextService securityContextService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        CustomerBookingController controller = new CustomerBookingController(
                bookingService, securityContextService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        objectMapper = new ObjectMapper().findAndRegisterModules();
        lenient().when(securityContextService.getCurrentUserId()).thenReturn(15L);
    }

    @Test
    void createReturns201AndPublicIdentifier() throws Exception {
        BookingResponse response = bookingResponse();
        when(bookingService.createBooking(eq(15L), any(CreateBookingRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reservationIds":["reservation-public-id"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.bookingId").value("booking-public-id"))
                .andExpect(jsonPath("$.data.bookingCode").value("LORAFILM-20260720-000001"))
                .andExpect(jsonPath("$.data.bookingStatus").value("PENDING_PAYMENT"));
    }

    @Test
    void invalidCreateRequestReturnsStructuredValidationError() throws Exception {
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reservationIds\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("reservationIds"));
    }

    @Test
    void listReturnsPaginationMetadata() throws Exception {
        BookingSummaryResponse summary = new BookingSummaryResponse();
        summary.setBookingId("booking-public-id");
        summary.setBookingStatus(BookingStatus.CONFIRMED);
        PagedResponse<BookingSummaryResponse> page = new PagedResponse<>(
                List.of(summary), 0, 10, 1, 1, true);
        when(bookingService.findByUser(15L, "CONFIRMED", null, null, 0, 10, "createdAt,desc"))
                .thenReturn(page);

        mockMvc.perform(get("/api/bookings").param("status", "CONFIRMED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].bookingId").value("booking-public-id"))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.last").value(true));
    }

    @Test
    void detailMapsNotFoundAndForbiddenWithoutDatabaseDetails() throws Exception {
        when(bookingService.findByPublicId(15L, "missing"))
                .thenThrow(new BookingNotFoundException("missing"));
        when(bookingService.findByPublicId(15L, "other-owner"))
                .thenThrow(new ForbiddenException("You cannot access this booking"));

        mockMvc.perform(get("/api/bookings/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("BOOKING_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Booking not found"));
        mockMvc.perform(get("/api/bookings/other-owner"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    @Test
    void cancelReturnsUpdatedBookingAndMapsInvalidTransition() throws Exception {
        BookingDetailResponse detail = new BookingDetailResponse();
        detail.setBookingId("booking-public-id");
        detail.setBookingStatus(BookingStatus.CANCELLED);
        when(bookingService.cancelBooking(eq(15L), eq("booking-public-id"), any(CancelBookingRequest.class)))
                .thenReturn(detail);
        when(bookingService.cancelBooking(eq(15L), eq("confirmed-booking"), any(CancelBookingRequest.class)))
                .thenThrow(new InvalidBookingStatusException("Only pending bookings can be cancelled"));

        mockMvc.perform(delete("/api/bookings/booking-public-id")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reasonCode\":\"USER_CANCEL\",\"reasonDetail\":\"Changed mind\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingStatus").value("CANCELLED"));

        mockMvc.perform(delete("/api/bookings/confirmed-booking")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_BOOKING_STATUS"));
    }

    @Test
    void malformedDateIsRejectedAtTransportLayer() throws Exception {
        mockMvc.perform(get("/api/bookings").param("fromDate", "20-07-2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"));
    }

    private static BookingResponse bookingResponse() {
        BookingResponse response = new BookingResponse();
        response.setBookingId("booking-public-id");
        response.setBookingCode("LORAFILM-20260720-000001");
        response.setShowtimeId(10L);
        response.setFinalAmount(new BigDecimal("200000"));
        response.setCurrency("VND");
        response.setBookingStatus(BookingStatus.PENDING_PAYMENT);
        response.setPaymentStatus(PaymentStatus.PENDING);
        response.setExpiresAt(Instant.parse("2026-07-20T10:15:00Z"));
        return response;
    }
}
