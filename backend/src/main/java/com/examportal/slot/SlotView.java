package com.examportal.slot;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;

public record SlotView(Long id, Long examinationId, Long examinerId, LocalDate date, LocalTime startTime,
        LocalTime endTime, int maxCapacity, int availableSeats, SlotStatus status, String meetingLink)
        implements Serializable {

    public static SlotView from(Slot slot) {
        return new SlotView(slot.getId(), slot.getExaminationId(), slot.getExaminerId(), slot.getDate(),
                slot.getStartTime(), slot.getEndTime(), slot.getMaxCapacity(), slot.getAvailableSeats(),
                slot.getStatus(), slot.getMeetingLink());
    }
}
