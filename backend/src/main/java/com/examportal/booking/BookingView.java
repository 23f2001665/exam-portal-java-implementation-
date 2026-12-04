package com.examportal.booking;

import java.time.LocalDateTime;

public record BookingView(Long id, Long examinationId, Long slotId, Long studentId, LocalDateTime bookingDate,
        BookingStatus status) {

    public static BookingView from(Booking booking) {
        return new BookingView(booking.getId(), booking.getExaminationId(), booking.getSlotId(),
                booking.getStudentId(), booking.getBookingDate(), booking.getStatus());
    }
}
