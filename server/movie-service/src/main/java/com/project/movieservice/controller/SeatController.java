package com.project.movieservice.controller;

import com.project.movieservice.common.ApiResponse;
import com.project.movieservice.dto.response.RoomSeatStructureResponse;
import com.project.movieservice.service.SeatService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms")
public class SeatController {

    private final SeatService seatService;

    public SeatController(SeatService seatService) {
        this.seatService = seatService;
    }

    @GetMapping("/{roomId}/seats")
    public ResponseEntity<ApiResponse<RoomSeatStructureResponse>> getRoomSeatLayout(@PathVariable Integer roomId) {
        RoomSeatStructureResponse data = seatService.getProtectedRoomSeatLayout(roomId);
        return ResponseEntity.ok(ApiResponse.success("Room seats retrieved successfully", data));
    }
}
