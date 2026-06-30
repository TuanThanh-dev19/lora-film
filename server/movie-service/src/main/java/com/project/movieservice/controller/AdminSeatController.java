package com.project.movieservice.controller;

import com.project.movieservice.common.ApiResponse;
import com.project.movieservice.dto.request.SeatBulkCreateRequest;
import com.project.movieservice.dto.request.SeatStatusUpdateRequest;
import com.project.movieservice.dto.request.SeatUpdateRequest;
import com.project.movieservice.dto.response.RoomSeatStructureResponse;
import com.project.movieservice.dto.response.SeatBulkCreateResponse;
import com.project.movieservice.dto.response.SeatDetailResponse;
import com.project.movieservice.service.SeatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN') or hasAuthority('SEAT_MANAGE') or hasAuthority('ROOM_MANAGE')")
public class AdminSeatController {

    private final SeatService seatService;

    public AdminSeatController(SeatService seatService) {
        this.seatService = seatService;
    }

    @GetMapping("/rooms/{roomId}/seats")
    public ResponseEntity<ApiResponse<RoomSeatStructureResponse>> getSeatsByRoom(@PathVariable Integer roomId) {
        RoomSeatStructureResponse data = seatService.getAdminSeatsByRoom(roomId);
        return ResponseEntity.ok(ApiResponse.success("Room seats retrieved successfully", data));
    }

    @GetMapping("/seats/{seatId}")
    public ResponseEntity<ApiResponse<SeatDetailResponse>> getSeatDetail(@PathVariable Long seatId) {
        SeatDetailResponse data = seatService.getAdminSeatDetail(seatId);
        return ResponseEntity.ok(ApiResponse.success("Seat retrieved successfully", data));
    }

    @PostMapping("/rooms/{roomId}/seats")
    public ResponseEntity<ApiResponse<SeatBulkCreateResponse>> bulkCreateSeats(
            @PathVariable Integer roomId,
            @Valid @RequestBody SeatBulkCreateRequest request) {
        SeatBulkCreateResponse data = seatService.bulkCreateSeats(roomId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Seats created successfully", data));
    }

    @PutMapping("/seats/{seatId}")
    public ResponseEntity<ApiResponse<SeatDetailResponse>> updateSeat(
            @PathVariable Long seatId,
            @Valid @RequestBody SeatUpdateRequest request) {
        SeatDetailResponse data = seatService.updateSeat(seatId, request);
        return ResponseEntity.ok(ApiResponse.success("Seat updated successfully", data));
    }

    @PatchMapping("/seats/{seatId}/status")
    public ResponseEntity<ApiResponse<SeatDetailResponse>> updateSeatStatus(
            @PathVariable Long seatId,
            @Valid @RequestBody SeatStatusUpdateRequest request) {
        SeatDetailResponse data = seatService.updateSeatStatus(seatId, request);
        return ResponseEntity.ok(ApiResponse.success("Seat status updated successfully", data));
    }
}
