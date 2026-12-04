package com.examportal.summary;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import com.examportal.audit.AuditAction;
import com.examportal.audit.AuditService;
import com.examportal.common.ApiException;
import com.examportal.config.AppProperties;
import com.examportal.security.AuthUser;

/**
 * Exports a student's examination history as CSV through a Redis-backed job queue. A request
 * stores a pending task and pushes its id onto a Redis list; a worker thread pops ids off the
 * list, builds the CSV and stores it on the task. The client polls the task. Tasks expire, so
 * nothing needs cleaning up, and any instance can serve the poll or do the work.
 */
@Service
public class ExportService {

    public enum State { PENDING, SUCCESS, FAILURE }

    public record Task(State state, String csv, String error) {
    }

    private static final Logger log = LoggerFactory.getLogger(ExportService.class);

    private static final String QUEUE = "exam:export:queue";
    private static final String TASK_PREFIX = "exam:export:task:";
    private static final Duration POLL_TIMEOUT = Duration.ofSeconds(2);

    private static final List<String> HEADER = List.of("booking_id", "student_id", "examination_name", "course_code",
            "course_name", "examination_date", "slot_start_time", "slot_end_time", "examiner_name", "total_marks",
            "booking_status");

    private final StringRedisTemplate redis;
    private final JdbcClient jdbc;
    private final AuditService audit;
    private final Duration retention;
    private volatile boolean running;

    public ExportService(StringRedisTemplate redis, JdbcClient jdbc, AuditService audit,
            AppProperties properties) {
        this.redis = redis;
        this.jdbc = jdbc;
        this.audit = audit;
        this.retention = properties.export().retention();
    }

    public String request(AuthUser student) {
        String taskId = UUID.randomUUID().toString();
        String key = TASK_PREFIX + taskId;
        redis.opsForHash().putAll(key, Map.of("owner", student.id().toString(), "state", State.PENDING.name()));
        redis.expire(key, retention);
        redis.opsForList().leftPush(QUEUE, taskId);
        audit.record(student, AuditAction.RESULTS_EXPORTED, "user", student.id(), null);
        return taskId;
    }

    /** Returns the caller's own task; another user's task id is treated as unknown. */
    public Task status(AuthUser student, String taskId) {
        Map<Object, Object> task = redis.opsForHash().entries(TASK_PREFIX + taskId);
        if (!student.id().toString().equals(task.get("owner"))) {
            throw ApiException.notFound("Export task not found or expired");
        }
        return new Task(State.valueOf((String) task.get("state")), (String) task.get("csv"),
                (String) task.get("error"));
    }

    @EventListener(ApplicationReadyEvent.class)
    void startWorker() {
        running = true;
        Thread.ofVirtual().name("export-worker").start(this::work);
    }

    @EventListener(ContextClosedEvent.class)
    void stopWorker() {
        running = false;
    }

    private void work() {
        while (running) {
            try {
                String taskId = redis.opsForList().rightPop(QUEUE, POLL_TIMEOUT);
                if (taskId != null) {
                    process(taskId);
                }
            } catch (RuntimeException ex) {
                if (!running) {
                    return;
                }
                log.warn("Export worker could not reach the queue, retrying: {}", ex.getMessage());
                pause();
            }
        }
    }

    private void process(String taskId) {
        String key = TASK_PREFIX + taskId;
        Object owner = redis.opsForHash().get(key, "owner");
        if (owner == null) {
            return; // The task expired before a worker got to it.
        }
        try {
            String csv = buildCsv(Long.valueOf((String) owner));
            redis.opsForHash().putAll(key, Map.of("state", State.SUCCESS.name(), "csv", csv));
        } catch (RuntimeException ex) {
            log.error("Export {} failed", taskId, ex);
            redis.opsForHash().putAll(key, Map.of("state", State.FAILURE.name(), "error", "Report generation failed"));
        }
    }

    /** Marks are included only once the examination's results have been published. */
    String buildCsv(Long studentId) {
        List<List<Object>> rows = jdbc.sql("""
                SELECT b.id,
                       b.student_id,
                       e.name,
                       c.code,
                       c.name,
                       s.date,
                       s.start_time,
                       s.end_time,
                       ex.first_name || coalesce(' ' || ex.last_name, ''),
                       CASE WHEN e.results_published THEN ev.total_marks END,
                       b.status
                FROM bookings b
                JOIN examinations e ON e.id = b.examination_id
                JOIN courses c ON c.id = e.course_id
                JOIN examination_slots s ON s.id = b.slot_id
                JOIN users ex ON ex.id = s.examiner_id
                LEFT JOIN evaluations ev ON ev.booking_id = b.id AND ev.status = 'submitted'
                WHERE b.student_id = :studentId
                ORDER BY s.date, s.start_time, b.id
                """)
                .param("studentId", studentId)
                .query((rs, rowNum) -> {
                    List<Object> row = new ArrayList<>(HEADER.size());
                    for (int i = 1; i <= HEADER.size(); i++) {
                        row.add(rs.getObject(i));
                    }
                    return row;
                })
                .list();
        return Csv.write(HEADER, rows);
    }

    private static void pause() {
        try {
            Thread.sleep(1000);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
