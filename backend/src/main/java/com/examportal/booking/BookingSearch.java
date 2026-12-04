package com.examportal.booking;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.examportal.common.ApiException;
import com.examportal.common.DbEnum;
import com.examportal.common.Inputs;

/** Admin search across all bookings, with the student, examination and slot each row refers to. */
@Repository
public class BookingSearch {

    private static final int LIMIT = 500;

    public record Row(Long id, BookingStatus status, LocalDateTime bookingDate, Long studentId, String studentName,
            String studentEmail, Long examinationId, String examinationName, Long slotId, LocalDate slotDate,
            LocalTime startTime, LocalTime endTime, String examinerName) {
    }

    private final JdbcClient jdbc;

    public BookingSearch(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Matches {@code query} against the student's name and email and the examination name. */
    public List<Row> search(String query, String status) {
        String text = Inputs.clean(query);
        String statusValue = null;
        if (Inputs.clean(status) != null) {
            statusValue = DbEnum.parse(BookingStatus.class, status)
                    .orElseThrow(() -> ApiException.badRequest("Invalid status value"))
                    .value();
        }
        return jdbc.sql("""
                SELECT b.id, b.status, b.booking_date,
                       u.id AS student_id, u.first_name || coalesce(' ' || u.last_name, '') AS student_name,
                       u.email AS student_email,
                       e.id AS examination_id, e.name AS examination_name,
                       s.id AS slot_id, s.date, s.start_time, s.end_time,
                       ex.first_name || coalesce(' ' || ex.last_name, '') AS examiner_name
                FROM bookings b
                JOIN users u ON u.id = b.student_id
                JOIN examinations e ON e.id = b.examination_id
                JOIN examination_slots s ON s.id = b.slot_id
                JOIN users ex ON ex.id = s.examiner_id
                WHERE (CAST(:status AS varchar) IS NULL OR b.status = :status)
                  AND (CAST(:pattern AS varchar) IS NULL
                       OR lower(u.email) LIKE :pattern ESCAPE '\\'
                       OR lower(u.first_name || coalesce(' ' || u.last_name, '')) LIKE :pattern ESCAPE '\\'
                       OR lower(e.name) LIKE :pattern ESCAPE '\\')
                ORDER BY b.booking_date DESC, b.id DESC
                LIMIT :limit
                """)
                .param("status", statusValue)
                .param("pattern", text == null ? null : Inputs.likePattern(text))
                .param("limit", LIMIT)
                .query((rs, rowNum) -> new Row(rs.getLong("id"),
                        DbEnum.parse(BookingStatus.class, rs.getString("status")).orElseThrow(),
                        rs.getObject("booking_date", LocalDateTime.class), rs.getLong("student_id"),
                        rs.getString("student_name"), rs.getString("student_email"), rs.getLong("examination_id"),
                        rs.getString("examination_name"), rs.getLong("slot_id"),
                        rs.getObject("date", LocalDate.class), rs.getObject("start_time", LocalTime.class),
                        rs.getObject("end_time", LocalTime.class), rs.getString("examiner_name")))
                .list();
    }
}
