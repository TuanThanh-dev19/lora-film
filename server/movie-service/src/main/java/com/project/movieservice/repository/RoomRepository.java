package com.project.movieservice.repository;

import com.project.movieservice.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface RoomRepository extends JpaRepository<Room, Integer>, JpaSpecificationExecutor<Room> {
    
    boolean existsByRoomNameIgnoreCase(String roomName);
    
    boolean existsByRoomNameIgnoreCaseAndIdNot(String roomName, Integer id);
    
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT r FROM Room r WHERE r.id = :id")
    java.util.Optional<Room> findByIdWithPessimisticLock(@org.springframework.data.repository.query.Param("id") Integer id);
}
