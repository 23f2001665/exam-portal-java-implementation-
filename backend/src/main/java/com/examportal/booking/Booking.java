package com.examportal.booking;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.examportal.common.BaseEntity;

@Entity
@Table(name = "bookings")
public class Booking extends BaseEntity {

    @Column(name = "examination_id", nullable = false)
    private Long examinationId;

    @Column(name = "slot_id", nullable = false)
    private Long slotId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "booking_date", nullable = false)
    private LocalDateTime bookingDate;

    @Column(nullable = false)
    private BookingStatus status = BookingStatus.BOOKED;

    protected Booking() {
    }

    public Booking(Long examinationId, Long slotId, Long studentId, LocalDateTime bookingDate) {
        this.examinationId = examinationId;
        this.slotId = slotId;
        this.studentId = studentId;
        this.bookingDate = bookingDate;
    }

    /** Reactivates a cancelled booking in a new slot. */
    public void rebook(Long slotId, LocalDateTime bookingDate) {
        this.slotId = slotId;
        this.bookingDate = bookingDate;
        this.status = BookingStatus.BOOKED;
    }

    public Long getExaminationId() {
        return examinationId;
    }

    public Long getSlotId() {
        return slotId;
    }

    public void setSlotId(Long slotId) {
        this.slotId = slotId;
    }

    public Long getStudentId() {
        return studentId;
    }

    public LocalDateTime getBookingDate() {
        return bookingDate;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }
}
