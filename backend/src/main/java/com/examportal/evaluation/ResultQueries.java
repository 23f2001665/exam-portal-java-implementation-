package com.examportal.evaluation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** What a student may see of their evaluations: only those of examinations with published results. */
@Repository
public class ResultQueries {

    public record CriterionScore(String criterionName, BigDecimal marks, BigDecimal maxMarks) {
    }

    public record StudentResult(Long evaluationId, Long bookingId, Long examinationId, String examinationName,
            String examinationType, String courseCode, String courseName, LocalDate examinationDate,
            LocalTime startTime, LocalTime endTime, String examinerName, BigDecimal totalMarks, BigDecimal maxMarks,
            String remarks, LocalDateTime evaluationDate, List<CriterionScore> scores) {
    }

    private final JdbcClient jdbc;

    public ResultQueries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<StudentResult> publishedResultsOf(Long studentId) {
        Map<Long, List<CriterionScore>> scores = new LinkedHashMap<>();
        jdbc.sql("""
                SELECT sc.evaluation_id, r.criterion_name, sc.marks, r.max_marks
                FROM evaluation_scores sc
                JOIN examination_rubrics r ON r.id = sc.rubric_id
                JOIN evaluations ev ON ev.id = sc.evaluation_id
                WHERE ev.student_id = :studentId
                ORDER BY r.id
                """)
                .param("studentId", studentId)
                .query((rs, rowNum) -> scores
                        .computeIfAbsent(rs.getLong("evaluation_id"), id -> new ArrayList<>())
                        .add(new CriterionScore(rs.getString("criterion_name"), rs.getBigDecimal("marks"),
                                rs.getBigDecimal("max_marks"))))
                .list();

        return jdbc.sql("""
                SELECT ev.id AS evaluation_id, b.id AS booking_id, e.id AS examination_id,
                       e.name AS examination_name, e.type AS examination_type,
                       c.code AS course_code, c.name AS course_name,
                       s.date, s.start_time, s.end_time,
                       ex.first_name || coalesce(' ' || ex.last_name, '') AS examiner_name,
                       ev.total_marks, e.max_marks, ev.remarks, ev.evaluation_date
                FROM evaluations ev
                JOIN bookings b ON b.id = ev.booking_id
                JOIN examinations e ON e.id = b.examination_id
                JOIN courses c ON c.id = e.course_id
                JOIN examination_slots s ON s.id = b.slot_id
                JOIN users ex ON ex.id = ev.examiner_id
                WHERE ev.student_id = :studentId AND ev.status = 'submitted' AND e.results_published
                ORDER BY s.date DESC, ev.id DESC
                """)
                .param("studentId", studentId)
                .query((rs, rowNum) -> new StudentResult(rs.getLong("evaluation_id"), rs.getLong("booking_id"),
                        rs.getLong("examination_id"), rs.getString("examination_name"),
                        rs.getString("examination_type"), rs.getString("course_code"), rs.getString("course_name"),
                        rs.getObject("date", LocalDate.class), rs.getObject("start_time", LocalTime.class),
                        rs.getObject("end_time", LocalTime.class), rs.getString("examiner_name"),
                        rs.getBigDecimal("total_marks"), rs.getBigDecimal("max_marks"), rs.getString("remarks"),
                        rs.getObject("evaluation_date", LocalDateTime.class),
                        scores.getOrDefault(rs.getLong("evaluation_id"), List.of())))
                .list();
    }
}
