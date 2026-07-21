package com.lorafilm.booking.booking.controller;

import com.lorafilm.booking.booking.dto.request.CancelBookingRequest;
import com.lorafilm.booking.booking.dto.request.CreateBookingRequest;
import com.lorafilm.booking.booking.dto.response.BookingDetailResponse;
import com.lorafilm.booking.booking.dto.response.BookingResponse;
import com.lorafilm.booking.booking.dto.response.BookingSummaryResponse;
import com.lorafilm.booking.booking.service.BookingService;
import com.lorafilm.booking.common.constant.ApiConstants;
import com.lorafilm.booking.common.response.ApiResponse;
import com.lorafilm.booking.common.response.PagedResponse;
import com.lorafilm.booking.security.service.SecurityContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@Validated
@RequestMapping(ApiConstants.BOOKING_ENDPOINT)
@Tag(name = "Customer Bookings", description = "Create and manage bookings owned by the authenticated customer")
@SecurityRequirement(name = "bearerAuth")
public class CustomerBookingController {

    private final BookingService bookingService;
    private final SecurityContextService securityContextService;

    public CustomerBookingController(
            BookingService bookingService, SecurityContextService securityContextService) {
        this.bookingService = bookingService;
        this.securityContextService = securityContextService;
    }

    @PostMapping
    @Operation(
            summary = "Create a booking",
            description = "Creates a PENDING_PAYMENT booking from active reservations owned by the authenticated user. "
                    + "The server supplies identity, pricing, booking code, statuses and payment deadline.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Booking created"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid reservation or showtime"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Reservation ownership violation"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Reservation expired or unavailable"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "Movie Service unavailable")
    })
    public ResponseEntity<ApiResponse<BookingResponse>> createBooking(
            @Valid @RequestBody CreateBookingRequest request) {
        BookingResponse response = bookingService.createBooking(
                securityContextService.getCurrentUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Booking created successfully", response));
    }

    @GetMapping
    @Operation(
            summary = "Get my bookings",
            description = "Returns only active (not soft-deleted) bookings owned by the authenticated user. "
                    + "Dates use ISO yyyy-MM-dd and sort uses an allowlisted field,direction pair.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Booking page returned"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid filter, date range, pagination or sort"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required")
    })
    public ResponseEntity<ApiResponse<PagedResponse<BookingSummaryResponse>>> getMyBookings(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int size,
            @RequestParam(required = false)
            @Parameter(description = "Booking status: PENDING_PAYMENT, CONFIRMED, COMPLETED, CANCELLED, EXPIRED or REFUNDED")
            String status,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "Inclusive creation date in yyyy-MM-dd format", example = "2026-07-01")
            LocalDate fromDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            @Parameter(description = "Inclusive creation date in yyyy-MM-dd format", example = "2026-07-31")
            LocalDate toDate,
            @RequestParam(defaultValue = "createdAt,desc")
            @Parameter(description = "Allowlisted field,direction. Fields: createdAt, bookingCode, finalAmount, status, expiresAt")
            String sort) {
        PagedResponse<BookingSummaryResponse> response = bookingService.findByUser(
                securityContextService.getCurrentUserId(), status, fromDate, toDate, page, size, sort);
        return ResponseEntity.ok(ApiResponse.success("Bookings retrieved successfully", response));
    }

    @GetMapping("/{bookingId}")
    @Operation(
            summary = "Get booking detail",
            description = "bookingId is the public UUID, not the internal numeric database ID. Only the owner may view it.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Booking returned"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Booking belongs to another user"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Booking not found")
    })
    public ResponseEntity<ApiResponse<BookingDetailResponse>> getBookingDetail(
            @PathVariable
            @Parameter(name = "bookingId", in = ParameterIn.PATH, required = true,
                    schema = @Schema(type = "string", format = "uuid"))
            String bookingId) {
        BookingDetailResponse response = bookingService.findByPublicId(
                securityContextService.getCurrentUserId(), bookingId);
        return ResponseEntity.ok(ApiResponse.success("Booking retrieved successfully", response));
    }

    @DeleteMapping("/{bookingId}")
    @Operation(
            summary = "Cancel a booking",
            description = "Only the owner can cancel, and only while the booking is PENDING_PAYMENT. "
                    + "An optional body may contain a reason code and detail.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Booking cancelled"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Invalid transition or request"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "Authentication required"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Booking belongs to another user"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Booking not found"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Optimistic locking conflict")
    })
    public ResponseEntity<ApiResponse<BookingDetailResponse>> cancelBooking(
            @PathVariable
            @Parameter(name = "bookingId", in = ParameterIn.PATH, required = true,
                    schema = @Schema(type = "string", format = "uuid"))
            String bookingId,
            @Valid @RequestBody(required = false) CancelBookingRequest request) {
        BookingDetailResponse response = bookingService.cancelBooking(
                securityContextService.getCurrentUserId(), bookingId, request);
        return ResponseEntity.ok(ApiResponse.success("Booking cancelled successfully", response));
    }
}
