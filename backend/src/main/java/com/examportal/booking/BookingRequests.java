package com.examportal.booking;

public final class BookingRequests {

    private BookingRequests() {
    }

    /** Body of both create and reschedule. */
    public record ChooseSlot(Long slotId) {
    }

    public record ChangeStatus(String status) {
    }
}
