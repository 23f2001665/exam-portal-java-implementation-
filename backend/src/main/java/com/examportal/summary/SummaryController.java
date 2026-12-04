package com.examportal.summary;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.examportal.security.AuthUser;

@RestController
@RequestMapping("/summary")
public class SummaryController {

    private static final MediaType TEXT_CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final SummaryQueries queries;
    private final ExportService exportService;

    public SummaryController(SummaryQueries queries, ExportService exportService) {
        this.queries = queries;
        this.exportService = exportService;
    }

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> users() {
        return Map.of("user_summary", queries.users());
    }

    @GetMapping("/examinations")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> examinations() {
        return Map.of("examinations_summary", queries.examinations());
    }

    @GetMapping("/bookings")
    public Map<String, Object> bookings(@AuthenticationPrincipal AuthUser user) {
        return Map.of("bookings_summary", queries.bookings(user));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> dashboard() {
        return Map.of("dashboard", queries.dashboard());
    }

    @GetMapping("/student")
    @PreAuthorize("hasRole('STUDENT')")
    public Map<String, Object> student(@AuthenticationPrincipal AuthUser student) {
        return Map.of("student_summary", queries.student(student.id()));
    }

    @GetMapping("/charts")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> charts() {
        return Map.of("charts", queries.charts());
    }

    @GetMapping("/export")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Map<String, Object>> requestExport(@AuthenticationPrincipal AuthUser student) {
        String taskId = exportService.request(student);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "message", "Report generation initiated.",
                "task_id", taskId));
    }

    /** Responds with the CSV itself once the task has succeeded, and with a JSON status until then. */
    @GetMapping("/export/{taskId}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Object> exportStatus(@AuthenticationPrincipal AuthUser student,
            @PathVariable String taskId) {
        ExportService.Task task = exportService.status(student, taskId);
        return switch (task.state()) {
            case SUCCESS -> ResponseEntity.ok()
                    .contentType(TEXT_CSV)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=examination_history.csv")
                    .body(task.csv());
            case PENDING -> ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("state", "PENDING", "status", "Pending..."));
            case FAILURE -> ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("state", "FAILURE", "status", task.error()));
        };
    }
}
