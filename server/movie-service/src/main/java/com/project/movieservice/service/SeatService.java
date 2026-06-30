package com.project.movieservice.service;

import com.project.movieservice.dto.request.SeatBulkCreateRequest;
import com.project.movieservice.dto.request.SeatStatusUpdateRequest;
import com.project.movieservice.dto.request.SeatUpdateRequest;
import com.project.movieservice.dto.response.RoomSeatStructureResponse;
import com.project.movieservice.dto.response.SeatBulkCreateResponse;
import com.project.movieservice.dto.response.SeatDetailResponse;
import com.project.movieservice.dto.response.SeatResponse;

import java.util.List;

public interface SeatService {

    RoomSeatStructureResponse getProtectedRoomSeatLayout(Integer roomId);

    RoomSeatStructureResponse getAdminSeatsByRoom(Integer roomId);

    SeatDetailResponse getAdminSeatDetail(Long seatId);

    SeatBulkCreateResponse bulkCreateSeats(Integer roomId, SeatBulkCreateRequest request);

    SeatDetailResponse updateSeat(Long seatId, SeatUpdateRequest request);

    SeatDetailResponse updateSeatStatus(Long seatId, SeatStatusUpdateRequest request);
}
