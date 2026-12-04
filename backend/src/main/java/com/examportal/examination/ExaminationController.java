package com.examportal.examination;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.examportal.security.AuthUser;

@RestController
@RequestMapping("/examinations")
public class ExaminationController {

    private final ExaminationService examinationService;

    public ExaminationController(ExaminationService examinationService) {
        this.examinationService = examinationService;
    }

    @GetMapping("/all")
    public Map<String, Object> all(@AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) String q, @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(name = "course_id", required = false) Long courseId) {
        ExaminationService.Filter filter = new ExaminationService.Filter(q, status, type, courseId);
        return Map.of("examinations",
                examinationService.search(user, filter).stream().map(ExaminationView::from).toList());
    }

    @GetMapping("/{examinationId}")
    public Map<String, Object> get(@AuthenticationPrincipal AuthUser user, @PathVariable Long examinationId) {
        return Map.of("examination_info", examinationService.getVisibleTo(user, examinationId));
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> create(@AuthenticationPrincipal AuthUser actor,
            @RequestBody ExaminationRequests.Save body) {
        Examination exam = examinationService.create(actor, body);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Examination created successfully",
                "examination_info", ExaminationView.from(exam)));
    }

    @PatchMapping("/{examinationId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> update(@AuthenticationPrincipal AuthUser actor, @PathVariable Long examinationId,
            @RequestBody ExaminationRequests.Save body) {
        examinationService.update(actor, examinationId, body);
        return Map.of("message", "Examination updated successfully");
    }

    @DeleteMapping("/{examinationId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> delete(@AuthenticationPrincipal AuthUser actor, @PathVariable Long examinationId) {
        examinationService.delete(actor, examinationId);
        return Map.of("message", "Examination deleted successfully");
    }

    @PatchMapping("/{examinationId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'EXAMINER')")
    public Map<String, Object> changeStatus(@AuthenticationPrincipal AuthUser actor,
            @PathVariable Long examinationId, @RequestBody ExaminationRequests.ChangeStatus body) {
        boolean changed = examinationService.changeStatus(actor, examinationId, body.status());
        if (!changed) {
            return Map.of("message", "Examination is already in the requested status");
        }
        return Map.of("message", "Examination status updated successfully", "status", body.status().trim().toLowerCase());
    }

    @PatchMapping("/{examinationId}/assign_examiner")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> assignExaminer(@AuthenticationPrincipal AuthUser actor,
            @PathVariable Long examinationId, @RequestBody ExaminationRequests.AssignExaminer body) {
        examinationService.assignExaminer(actor, examinationId, body.examinerId());
        return Map.of("message", "Examination examiner updated successfully");
    }

    @PostMapping("/{examinationId}/publish_results")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> publishResults(@AuthenticationPrincipal AuthUser actor,
            @PathVariable Long examinationId) {
        boolean published = examinationService.publishResults(actor, examinationId);
        return Map.of("message",
                published ? "Examination results published successfully" : "Results already published");
    }
}
