package com.lorafilm.booking.infrastructure.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "booking_sequence_numbers", uniqueConstraints = @UniqueConstraint(name = "uk_sequence", columnNames = {
        "sequence_name", "sequence_date" }))
public class BookingSequenceNumber {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "sequence_name", length = 100, nullable = false)
    private String sequenceName;

    @Column(name = "sequence_date", nullable = false)
    private LocalDate sequenceDate;

    @Column(name = "current_value", nullable = false)
    private Long currentValue = 0L;

    @Column(name = "updated_at")
    private Instant updatedAt;

    protected BookingSequenceNumber() {
    }

    public Long getId() {
        return id;
    }

    public String getSequenceName() {
        return sequenceName;
    }

    public LocalDate getSequenceDate() {
        return sequenceDate;
    }

    public Long getCurrentValue() {
        return currentValue;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
