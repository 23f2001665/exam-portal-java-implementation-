package com.examportal.rubric;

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
import org.springframework.web.bind.annotation.RestController;

import com.examportal.security.AuthUser;

@RestController
@RequestMapping("/rubrics")
public class RubricController {

    private final RubricService rubricService;

    public RubricController(RubricService rubricService) {
        this.rubricService = rubricService;
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> create(@AuthenticationPrincipal AuthUser actor,
            @RequestBody RubricRequest body) {
        Rubric rubric = rubricService.create(actor, body);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Examination rubric created successfully",
                "rubric_info", RubricView.from(rubric)));
    }

    @GetMapping("/examination/{examinationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'EXAMINER')")
    public Map<String, Object> forExamination(@AuthenticationPrincipal AuthUser user,
            @PathVariable Long examinationId) {
        return Map.of("rubrics", rubricService.findForExamination(user, examinationId));
    }

    @GetMapping("/{rubricId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'EXAMINER')")
    public Map<String, Object> get(@AuthenticationPrincipal AuthUser user, @PathVariable Long rubricId) {
        return Map.of("rubric_info", RubricView.from(rubricService.get(user, rubricId)));
    }

    @PatchMapping("/{rubricId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> update(@AuthenticationPrincipal AuthUser actor, @PathVariable Long rubricId,
            @RequestBody RubricRequest body) {
        rubricService.update(actor, rubricId, body);
        return Map.of("message", "Examination rubric updated successfully");
    }

    @DeleteMapping("/{rubricId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> delete(@AuthenticationPrincipal AuthUser actor, @PathVariable Long rubricId) {
        rubricService.delete(actor, rubricId);
        return Map.of("message", "Examination rubric deleted successfully");
    }
}
