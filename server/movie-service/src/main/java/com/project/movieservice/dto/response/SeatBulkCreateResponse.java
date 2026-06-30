package com.project.movieservice.dto.response;

public class SeatBulkCreateResponse {
    private Integer roomId;
    private int createdCount;

    public SeatBulkCreateResponse() {
    }

    public SeatBulkCreateResponse(Integer roomId, int createdCount) {
        this.roomId = roomId;
        this.createdCount = createdCount;
    }

    public Integer getRoomId() {
        return roomId;
    }

    public void setRoomId(Integer roomId) {
        this.roomId = roomId;
    }

    public int getCreatedCount() {
        return createdCount;
    }

    public void setCreatedCount(int createdCount) {
        this.createdCount = createdCount;
    }
}
