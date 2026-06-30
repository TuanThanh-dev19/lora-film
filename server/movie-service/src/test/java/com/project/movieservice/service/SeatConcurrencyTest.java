package com.project.movieservice.service;

import com.project.movieservice.dto.request.SeatBulkCreateRequest;
import com.project.movieservice.dto.request.SeatCreateItemRequest;
import com.project.movieservice.entity.Room;
import com.project.movieservice.enumtype.RoomStatus;
import com.project.movieservice.enumtype.ScreenType;
import com.project.movieservice.repository.RoomRepository;
import com.project.movieservice.repository.SeatRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
public class SeatConcurrencyTest {

    @Autowired
    private SeatService seatService;

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private SeatRepository seatRepository;

    private Room room;

    @BeforeEach
    void setUp() {
        seatRepository.deleteAll();
        roomRepository.deleteAll();

        room = new Room("Concurrent Room", 10, ScreenType.STANDARD, RoomStatus.ACTIVE);
        room = roomRepository.save(room);
    }

    @AfterEach
    void tearDown() {
        seatRepository.deleteAll();
        roomRepository.deleteAll();
    }

    @Test
    void testBulkCreateConcurrency_CapacityExceeded() {
        // Request 1: 6 seats
        SeatBulkCreateRequest req1 = new SeatBulkCreateRequest();
        List<SeatCreateItemRequest> seats1 = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            SeatCreateItemRequest item = new SeatCreateItemRequest();
            item.setSeatRow("A");
            item.setSeatNumber(i);
            item.setSeatType("STANDARD");
            item.setStatus("ACTIVE");
            seats1.add(item);
        }
        req1.setSeats(seats1);

        // Request 2: 5 seats
        SeatBulkCreateRequest req2 = new SeatBulkCreateRequest();
        List<SeatCreateItemRequest> seats2 = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            SeatCreateItemRequest item = new SeatCreateItemRequest();
            item.setSeatRow("B");
            item.setSeatNumber(i);
            item.setSeatType("STANDARD");
            item.setStatus("ACTIVE");
            seats2.add(item);
        }
        req2.setSeats(seats2);

        // Run concurrently
        CompletableFuture<Void> future1 = CompletableFuture.runAsync(() -> seatService.bulkCreateSeats(room.getId(), req1));
        CompletableFuture<Void> future2 = CompletableFuture.runAsync(() -> seatService.bulkCreateSeats(room.getId(), req2));

        try {
            CompletableFuture.allOf(future1, future2).join();
        } catch (CompletionException ex) {
            // One should fail because 6 + 5 > 10 (Total Seats)
            assertTrue(ex.getCause().getMessage().contains("Total seats mismatch") || ex.getCause().getMessage().contains("Room capacity exceeded"));
        }

        long totalSeats = seatRepository.countByRoomId(room.getId());
        assertTrue(totalSeats == 6 || totalSeats == 5);
    }
}
