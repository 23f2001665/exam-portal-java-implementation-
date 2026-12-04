package com.examportal.slot;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.examportal.common.BaseEntity;

@Entity
@Table(name = "examination_slots")
public class Slot extends BaseEntity {

    @Column(name = "examination_id", nullable = false)
    private Long examinationId;

    @Column(name = "examiner_id", nullable = false)
    private Long examinerId;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "max_capacity", nullable = false)
    private int maxCapacity = 1;

    @Column(name = "available_seats", nullable = false)
    private int availableSeats = 1;

    @Column(nullable = false)
    private SlotStatus status = SlotStatus.AVAILABLE;

    @Column(name = "meeting_link")
    private String meetingLink;

    protected Slot() {
    }

    public Slot(Long examinationId, Long examinerId, LocalDate date, LocalTime startTime, LocalTime endTime,
            int capacity, String meetingLink) {
        this.examinationId = examinationId;
        this.examinerId = examinerId;
        this.date = date;
        this.startTime = startTime;
        this.endTime = endTime;
        this.maxCapacity = capacity;
        this.availableSeats = capacity;
        this.meetingLink = meetingLink;
    }

    /** Takes one seat; the slot becomes full when the last seat goes. */
    public void takeSeat() {
        if (status != SlotStatus.AVAILABLE || availableSeats <= 0) {
            throw new IllegalStateException("Slot " + getId() + " has no seat to take");
        }
        availableSeats--;
        if (availableSeats == 0) {
            status = SlotStatus.FULL;
        }
    }

    /** Gives one seat back. Cancelled and completed slots are left untouched. */
    public void releaseSeat() {
        if (status != SlotStatus.AVAILABLE && status != SlotStatus.FULL) {
            return;
        }
        availableSeats = Math.min(availableSeats + 1, maxCapacity);
        status = SlotStatus.AVAILABLE;
    }

    /** Sets the capacity of a slot that has no bookings yet. */
    public void resetCapacity(int capacity) {
        this.maxCapacity = capacity;
        this.availableSeats = capacity;
    }

    public Long getExaminationId() {
        return examinationId;
    }

    public Long getExaminerId() {
        return examinerId;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public int getMaxCapacity() {
        return maxCapacity;
    }

    public int getAvailableSeats() {
        return availableSeats;
    }

    public SlotStatus getStatus() {
        return status;
    }

    public void setStatus(SlotStatus status) {
        this.status = status;
    }

    public String getMeetingLink() {
        return meetingLink;
    }

    public void setMeetingLink(String meetingLink) {
        this.meetingLink = meetingLink;
    }
}
