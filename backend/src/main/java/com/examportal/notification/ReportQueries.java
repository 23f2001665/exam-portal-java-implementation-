package com.examportal.notification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ReportQueries {

    public record Reminder(String studentEmail, String studentName, String examinationName, String courseName,
            LocalDate date, LocalTime startTime, LocalTime endTime, String meetingLink, String examinerName,
            String instructions) {
    }

    public record PublishedResult(String studentEmail, String studentName, String examinationName,
            BigDecimal totalMarks, BigDecimal maxMarks, String remarks) {
    }

    public record ActiveExaminer(String name, String email, long evaluations) {
    }

    public record MonthlyReport(long examinationsConducted, long studentsEvaluated, long completedBookings,
            long pendingEvaluations, List<ActiveExaminer> activeExaminers) {
    }

    private final JdbcClient jdbc;

    public ReportQueries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Active bookings of active students whose slot is on the given date, grouped by student. */
    public List<Reminder> remindersFor(LocalDate date) {
        return jdbc.sql("""
                SELECT u.email                                              AS student_email,
                       u.first_name || coalesce(' ' || u.last_name, '')     AS student_name,
                       e.name                                               AS examination_name,
                       c.name                                               AS course_name,
                       s.date, s.start_time, s.end_time, s.meeting_link,
                       ex.first_name || coalesce(' ' || ex.last_name, '')   AS examiner_name,
                       e.instructions
                FROM bookings b
                JOIN users u ON u.id = b.student_id
                JOIN examinations e ON e.id = b.examination_id
                JOIN courses c ON c.id = e.course_id
                JOIN examination_slots s ON s.id = b.slot_id
                JOIN users ex ON ex.id = s.examiner_id
                WHERE b.status = 'booked' AND u.is_active AND s.date = :date
                ORDER BY u.email, s.start_time
                """)
                .param("date", date)
                .query((rs, rowNum) -> new Reminder(rs.getString("student_email"), rs.getString("student_name"),
                        rs.getString("examination_name"), rs.getString("course_name"),
                        rs.getObject("date", LocalDate.class), rs.getObject("start_time", LocalTime.class),
                        rs.getObject("end_time", LocalTime.class), rs.getString("meeting_link"),
                        rs.getString("examiner_name"), rs.getString("instructions")))
                .list();
    }

    /** Submitted evaluations of one examination, for telling each active student their result. */
    public List<PublishedResult> resultsOf(Long examinationId) {
        return jdbc.sql("""
                SELECT u.email, u.first_name || coalesce(' ' || u.last_name, '') AS student_name,
                       e.name AS examination_name, ev.total_marks, e.max_marks, ev.remarks
                FROM evaluations ev
                JOIN bookings b ON b.id = ev.booking_id
                JOIN examinations e ON e.id = b.examination_id
                JOIN users u ON u.id = ev.student_id
                WHERE e.id = :examinationId AND ev.status = 'submitted' AND u.is_active
                ORDER BY u.id
                """)
                .param("examinationId", examinationId)
                .query((rs, rowNum) -> new PublishedResult(rs.getString("email"), rs.getString("student_name"),
                        rs.getString("examination_name"), rs.getBigDecimal("total_marks"),
                        rs.getBigDecimal("max_marks"), rs.getString("remarks")))
                .list();
    }

    /** Activity for slots dated within the given month. */
    public MonthlyReport monthlyReport(YearMonth month) {
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();

        List<ActiveExaminer> activeExaminers = jdbc.sql("""
                SELECT u.first_name || coalesce(' ' || u.last_name, '') AS name, u.email, count(*) AS evaluations
                FROM evaluations ev
                JOIN bookings b ON b.id = ev.booking_id
                JOIN examination_slots s ON s.id = b.slot_id
                JOIN users u ON u.id = ev.examiner_id
                WHERE ev.status = 'submitted' AND s.date BETWEEN :from AND :to
                GROUP BY u.id
                ORDER BY count(*) DESC, u.id
                LIMIT 5
                """)
                .param("from", from)
                .param("to", to)
                .query((rs, rowNum) -> new ActiveExaminer(rs.getString("name"), rs.getString("email"),
                        rs.getLong("evaluations")))
                .list();

        return jdbc.sql("""
                SELECT count(DISTINCT b.examination_id)                                            AS examinations,
                       count(DISTINCT ev.student_id) FILTER (WHERE ev.status = 'submitted')        AS students,
                       count(DISTINCT b.id) FILTER (WHERE b.status = 'completed')                  AS completed,
                       count(DISTINCT ev.id) FILTER (WHERE ev.status = 'pending' AND b.status = 'booked') AS pending
                FROM bookings b
                JOIN examination_slots s ON s.id = b.slot_id
                LEFT JOIN evaluations ev ON ev.booking_id = b.id
                WHERE s.date BETWEEN :from AND :to AND b.status <> 'cancelled'
                """)
                .param("from", from)
                .param("to", to)
                .query((rs, rowNum) -> new MonthlyReport(rs.getLong("examinations"), rs.getLong("students"),
                        rs.getLong("completed"), rs.getLong("pending"), activeExaminers))
                .single();
    }
}
