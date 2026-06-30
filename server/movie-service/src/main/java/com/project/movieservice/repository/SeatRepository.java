package com.project.movieservice.repository;

import com.project.movieservice.entity.Seat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SeatRepository extends JpaRepository<Seat, Long> {

    List<Seat> findByRoomIdOrderBySeatRowAscSeatNumberAsc(Integer roomId);

    List<Seat> findAllByRoomId(Integer roomId);

    boolean existsByRoomIdAndSeatRowAndSeatNumber(Integer roomId, String seatRow, Integer seatNumber);

    long countByRoomId(Integer roomId);
}
