package com.project.movieservice.service.impl;

import com.project.movieservice.dto.request.SeatBulkCreateRequest;
import com.project.movieservice.dto.request.SeatCreateItemRequest;
import com.project.movieservice.dto.request.SeatStatusUpdateRequest;
import com.project.movieservice.dto.request.SeatUpdateRequest;
import com.project.movieservice.dto.response.RoomSeatStructureResponse;
import com.project.movieservice.dto.response.SeatBulkCreateResponse;
import com.project.movieservice.dto.response.SeatDetailResponse;
import com.project.movieservice.dto.response.SeatResponse;
import com.project.movieservice.entity.Room;
import com.project.movieservice.entity.Seat;
import com.project.movieservice.enumtype.RoomStatus;
import com.project.movieservice.enumtype.SeatStatus;
import com.project.movieservice.enumtype.SeatType;
import com.project.movieservice.exception.BusinessException;
import com.project.movieservice.repository.RoomRepository;
import com.project.movieservice.repository.SeatRepository;
import com.project.movieservice.service.SeatService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class SeatServiceImpl implements SeatService {

    private final SeatRepository seatRepository;
    private final RoomRepository roomRepository;

    public SeatServiceImpl(SeatRepository seatRepository, RoomRepository roomRepository) {
        this.seatRepository = seatRepository;
        this.roomRepository = roomRepository;
    }

    @Override
    public RoomSeatStructureResponse getProtectedRoomSeatLayout(Integer roomId) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new BusinessException("Room not found", "ROOM_NOT_FOUND", HttpStatus.NOT_FOUND));

        if (room.getStatus() == RoomStatus.MAINTENANCE || room.getStatus() == RoomStatus.INACTIVE) {
            throw new BusinessException("Room is not available", "ROOM_NOT_AVAILABLE", HttpStatus.CONFLICT);
        }

        return buildRoomSeatStructureResponse(room);
    }

    @Override
    public RoomSeatStructureResponse getAdminSeatsByRoom(Integer roomId) {
        Room room = roomRepository.findById(roomId)
                .orElseThrow(() -> new BusinessException("Room not found", "ROOM_NOT_FOUND", HttpStatus.NOT_FOUND));

        return buildRoomSeatStructureResponse(room);
    }

    private RoomSeatStructureResponse buildRoomSeatStructureResponse(Room room) {
        List<Seat> seats = seatRepository.findByRoomIdOrderBySeatRowAscSeatNumberAsc(room.getId());

        RoomSeatStructureResponse response = new RoomSeatStructureResponse();
        response.setRoomId(room.getId());
        response.setRoomName(room.getRoomName());
        response.setScreenType(room.getScreenType().name());
        response.setTotalSeats(room.getTotalSeats());

        List<SeatResponse> seatResponses = seats.stream().map(seat -> {
            SeatResponse sr = new SeatResponse();
            sr.setId(seat.getId());
            sr.setSeatRow(seat.getSeatRow());
            sr.setSeatNumber(seat.getSeatNumber());
            sr.setSeatType(seat.getSeatType().name());
            sr.setStatus(seat.getStatus().name());
            return sr;
        }).collect(Collectors.toList());

        response.setSeats(seatResponses);
        return response;
    }

    @Override
    public SeatDetailResponse getAdminSeatDetail(Long seatId) {
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new BusinessException("Seat not found", "SEAT_NOT_FOUND", HttpStatus.NOT_FOUND));
        return buildSeatDetailResponse(seat);
    }

    @Override
    @Transactional
    public SeatBulkCreateResponse bulkCreateSeats(Integer roomId, SeatBulkCreateRequest request) {
        Room room = roomRepository.findByIdWithPessimisticLock(roomId)
                .orElseThrow(() -> new BusinessException("Room not found", "ROOM_NOT_FOUND", HttpStatus.NOT_FOUND));

        List<SeatCreateItemRequest> itemRequests = request.getSeats();
        if (itemRequests == null || itemRequests.isEmpty()) {
            throw new BusinessException("Seats list cannot be empty", "SEAT_BATCH_VALIDATION_FAILED", HttpStatus.BAD_REQUEST);
        }

        // 1. Validate inside request for duplicates
        Set<String> requestPositions = new HashSet<>();
        for (SeatCreateItemRequest item : itemRequests) {
            String position = item.getSeatRow().trim().toUpperCase() + "-" + item.getSeatNumber();
            if (!requestPositions.add(position)) {
                throw new BusinessException("Duplicate seat position in request: " + position, "SEAT_BATCH_VALIDATION_FAILED", HttpStatus.BAD_REQUEST);
            }
        }

        // 2. Load existing seats for the room and check duplicates
        List<Seat> existingSeats = seatRepository.findAllByRoomId(roomId);
        Set<String> dbPositions = existingSeats.stream()
                .map(s -> s.getSeatRow() + "-" + s.getSeatNumber())
                .collect(Collectors.toSet());

        List<Seat> seatsToSave = new ArrayList<>();
        for (SeatCreateItemRequest item : itemRequests) {
            String seatRow = item.getSeatRow().trim().toUpperCase();
            String position = seatRow + "-" + item.getSeatNumber();

            if (dbPositions.contains(position)) {
                throw new BusinessException("Seat already exists in database: " + position, "SEAT_ALREADY_EXISTS", HttpStatus.CONFLICT);
            }

            SeatType seatType;
            try {
                seatType = SeatType.valueOf(item.getSeatType());
            } catch (IllegalArgumentException e) {
                throw new BusinessException("Invalid seat type", "SEAT_INVALID_TYPE", HttpStatus.BAD_REQUEST);
            }

            SeatStatus status;
            try {
                status = SeatStatus.valueOf(item.getStatus());
            } catch (IllegalArgumentException e) {
                throw new BusinessException("Invalid seat status", "SEAT_INVALID_STATUS", HttpStatus.BAD_REQUEST);
            }

            Seat newSeat = new Seat(room, seatRow, item.getSeatNumber(), seatType, status);
            seatsToSave.add(newSeat);
        }

        // 3. Check capacity
        long currentSeatCount = seatRepository.countByRoomId(roomId);
        if (currentSeatCount + seatsToSave.size() > room.getTotalSeats()) {
            throw new BusinessException("Total seats mismatch. Room capacity exceeded.", "ROOM_TOTAL_SEATS_MISMATCH", HttpStatus.CONFLICT);
        }

        seatRepository.saveAll(seatsToSave);

        return new SeatBulkCreateResponse(roomId, seatsToSave.size());
    }

    @Override
    @Transactional
    public SeatDetailResponse updateSeat(Long seatId, SeatUpdateRequest request) {
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new BusinessException("Seat not found", "SEAT_NOT_FOUND", HttpStatus.NOT_FOUND));

        String newSeatRow = request.getSeatRow().trim().toUpperCase();
        if (!seat.getSeatRow().equals(newSeatRow) || !seat.getSeatNumber().equals(request.getSeatNumber())) {
            throw new BusinessException("Cannot update seat position. Please create a new seat instead.", "SEAT_INVALID_POSITION", HttpStatus.BAD_REQUEST);
        }

        SeatType seatType;
        try {
            seatType = SeatType.valueOf(request.getSeatType());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid seat type", "SEAT_INVALID_TYPE", HttpStatus.BAD_REQUEST);
        }

        SeatStatus status;
        try {
            status = SeatStatus.valueOf(request.getStatus());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid seat status", "SEAT_INVALID_STATUS", HttpStatus.BAD_REQUEST);
        }

        seat.setSeatType(seatType);
        seat.setStatus(status);
        
        seatRepository.save(seat);

        return buildSeatDetailResponse(seat);
    }

    @Override
    @Transactional
    public SeatDetailResponse updateSeatStatus(Long seatId, SeatStatusUpdateRequest request) {
        Seat seat = seatRepository.findById(seatId)
                .orElseThrow(() -> new BusinessException("Seat not found", "SEAT_NOT_FOUND", HttpStatus.NOT_FOUND));

        SeatStatus newStatus;
        try {
            newStatus = SeatStatus.valueOf(request.getStatus());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid seat status", "SEAT_INVALID_STATUS", HttpStatus.BAD_REQUEST);
        }

        if (seat.getStatus() == newStatus) {
            throw new BusinessException("Seat is already in the requested status", "SEAT_INVALID_STATUS_TRANSITION", HttpStatus.CONFLICT);
        }

        if (seat.getStatus() == SeatStatus.INACTIVE && newStatus == SeatStatus.MAINTENANCE) {
             throw new BusinessException("Invalid transition from INACTIVE to MAINTENANCE", "SEAT_INVALID_STATUS_TRANSITION", HttpStatus.CONFLICT);
        }

        seat.setStatus(newStatus);
        seatRepository.save(seat);

        return buildSeatDetailResponse(seat);
    }

    private SeatDetailResponse buildSeatDetailResponse(Seat seat) {
        SeatDetailResponse response = new SeatDetailResponse();
        response.setId(seat.getId());
        response.setRoomId(seat.getRoom().getId());
        response.setRoomName(seat.getRoom().getRoomName());
        response.setSeatRow(seat.getSeatRow());
        response.setSeatNumber(seat.getSeatNumber());
        response.setSeatType(seat.getSeatType().name());
        response.setStatus(seat.getStatus().name());
        return response;
    }
}
