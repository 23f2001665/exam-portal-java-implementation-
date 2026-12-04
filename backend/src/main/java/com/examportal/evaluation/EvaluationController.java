package com.examportal.evaluation;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.examportal.security.AuthUser;

@RestController
@RequestMapping("/evaluations")
public class EvaluationController {

    private final EvaluationService evaluationService;
    private final ResultQueries resultQueries;

    public EvaluationController(EvaluationService evaluationService, ResultQueries resultQueries) {
        this.evaluationService = evaluationService;
        this.resultQueries = resultQueries;
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('EXAMINER')")
    public ResponseEntity<Map<String, Object>> create(@AuthenticationPrincipal AuthUser examiner,
            @RequestBody EvaluationRequest body) {
        EvaluationView evaluation = evaluationService.submit(examiner, body);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Evaluation submitted successfully",
                "evaluation_info", evaluation));
    }

    @GetMapping("/pending")
    @PreAuthorize("hasRole('EXAMINER')")
    public Map<String, Object> pending(@AuthenticationPrincipal AuthUser examiner) {
        return Map.of("evaluations", evaluationService.findPendingFor(examiner));
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> all() {
        return Map.of("evaluations", evaluationService.findAll());
    }

    /** A student's own marks, remarks and rubric breakdown, for examinations whose results are published. */
    @GetMapping("/mine")
    @PreAuthorize("hasRole('STUDENT')")
    public Map<String, Object> mine(@AuthenticationPrincipal AuthUser student) {
        return Map.of("results", resultQueries.publishedResultsOf(student.id()));
    }

    @GetMapping("/examination/{examinationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'EXAMINER')")
    public Map<String, Object> forExamination(@AuthenticationPrincipal AuthUser user,
            @PathVariable Long examinationId) {
        return Map.of("evaluations", evaluationService.findForExamination(user, examinationId));
    }
}
