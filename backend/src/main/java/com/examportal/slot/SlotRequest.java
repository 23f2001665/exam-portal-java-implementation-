package com.examportal.slot;

/**
 * Body of both create and update; on update every field is optional and {@code examinationId} is
 * ignored. {@code date} is {@code YYYY-MM-DD}, times are {@code HH:MM}.
 */
public record SlotRequest(Long examinationId, String date, String startTime, String endTime, Integer maxCapacity,
        String meetingLink) {
}
