package com.examportal.summary;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.examportal.security.AuthUser;

/** Aggregate counts for the dashboards. Column aliases are the JSON field names of the API. */
@Repository
public class SummaryQueries {

    private final JdbcClient jdbc;

    public SummaryQueries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> users() {
        return jdbc.sql("""
                SELECT count(*)                                                       AS total_users,
                       count(*) FILTER (WHERE is_active)                              AS active_users,
                       count(*) FILTER (WHERE NOT is_active)                          AS inactive_users,
                       count(*) FILTER (WHERE is_active AND role = 'student')         AS active_students,
                       count(*) FILTER (WHERE NOT is_active AND role = 'student')     AS inactive_students,
                       count(*) FILTER (WHERE is_active AND role = 'examiner')        AS active_examiners,
                       count(*) FILTER (WHERE NOT is_active AND role = 'examiner')    AS inactive_examiners,
                       count(*) FILTER (WHERE role = 'admin')                         AS admins
                FROM users
                """).query().singleRow();
    }

    public Map<String, Object> examinations() {
        return jdbc.sql("""
                SELECT count(*)                                         AS total_examinations,
                       count(*) FILTER (WHERE status = 'draft')         AS draft_examinations,
                       count(*) FILTER (WHERE status = 'slot_creation') AS slot_creation_examinations,
                       count(*) FILTER (WHERE status = 'booking_open')  AS booking_open_examinations,
                       count(*) FILTER (WHERE status = 'closed')        AS closed_examinations,
                       count(*) FILTER (WHERE status = 'completed')     AS completed_examinations
                FROM examinations
                """).query().singleRow();
    }

    /** Counts all bookings for an admin, those in their own slots for an examiner, their own for a student. */
    public Map<String, Object> bookings(AuthUser user) {
        String scope = switch (user.role()) {
            case ADMIN -> "";
            case EXAMINER -> "JOIN examination_slots s ON s.id = b.slot_id WHERE s.examiner_id = :userId";
            case STUDENT -> "WHERE b.student_id = :userId";
        };
        return jdbc.sql("""
                SELECT count(*)                                       AS total_bookings,
                       count(*) FILTER (WHERE b.status = 'booked')    AS booked_bookings,
                       count(*) FILTER (WHERE b.status = 'cancelled') AS cancelled_bookings,
                       count(*) FILTER (WHERE b.status = 'completed') AS completed_bookings
                FROM bookings b
                """ + scope)
                .param("userId", user.id())
                .query().singleRow();
    }

    public Map<String, Object> dashboard() {
        return jdbc.sql("""
                SELECT (SELECT count(*) FROM courses)                        AS total_courses,
                       (SELECT count(*) FROM examinations)                   AS total_examinations,
                       (SELECT count(*) FROM users WHERE role = 'student')   AS total_students,
                       (SELECT count(*) FROM users WHERE role = 'examiner')  AS total_examiners,
                       (SELECT count(*) FROM examination_slots)              AS total_slots,
                       (SELECT count(*) FROM bookings)                       AS total_bookings
                """).query().singleRow();
    }

    /** What the student dashboard shows at a glance. */
    public Map<String, Object> student(Long studentId) {
        return jdbc.sql("""
                SELECT (SELECT count(*) FROM examinations WHERE status = 'booking_open') AS available_examinations,
                       (SELECT count(*) FROM examination_slots s
                         JOIN examinations e ON e.id = s.examination_id
                        WHERE e.status = 'booking_open' AND s.status = 'available')      AS available_slots,
                       (SELECT count(*) FROM bookings
                        WHERE student_id = :studentId AND status = 'booked')             AS upcoming_examinations,
                       (SELECT count(*) FROM evaluations ev
                         JOIN bookings b ON b.id = ev.booking_id
                         JOIN examinations e ON e.id = b.examination_id
                        WHERE ev.student_id = :studentId AND ev.status = 'submitted'
                          AND e.results_published)                                       AS published_results
                """)
                .param("studentId", studentId)
                .query().singleRow();
    }

    /** Series for the admin charts. Every value is text or a number so it can go straight into JSON. */
    public Map<String, Object> charts() {
        List<Map<String, Object>> popularExaminations = jdbc.sql("""
                SELECT e.name AS label, count(b.id) AS value
                FROM examinations e
                JOIN bookings b ON b.examination_id = e.id AND b.status <> 'cancelled'
                GROUP BY e.id
                ORDER BY count(b.id) DESC, e.id
                LIMIT 8
                """).query().listOfRows();

        List<Map<String, Object>> examinerWorkload = jdbc.sql("""
                SELECT u.first_name || coalesce(' ' || u.last_name, '') AS label,
                       (SELECT count(*) FROM examination_slots s WHERE s.examiner_id = u.id) AS slots,
                       (SELECT count(*) FROM bookings b
                         JOIN examination_slots s ON s.id = b.slot_id
                        WHERE s.examiner_id = u.id AND b.status <> 'cancelled')            AS bookings,
                       (SELECT count(*) FROM evaluations ev
                        WHERE ev.examiner_id = u.id AND ev.status = 'submitted')           AS evaluations
                FROM users u
                WHERE u.role = 'examiner'
                ORDER BY bookings DESC, u.id
                LIMIT 8
                """).query().listOfRows();

        List<Map<String, Object>> bookingTrend = jdbc.sql("""
                SELECT to_char(day, 'DD Mon') AS label, count(b.id) AS value
                FROM generate_series(LOCALTIMESTAMP::date - 13, LOCALTIMESTAMP::date, interval '1 day') AS day
                LEFT JOIN bookings b ON b.booking_date::date = day::date
                GROUP BY day
                ORDER BY day
                """).query().listOfRows();

        return Map.of("popular_examinations", popularExaminations, "examiner_workload", examinerWorkload,
                "booking_trend", bookingTrend);
    }
}
