package com.examportal.course;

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
@RequestMapping("/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/all")
    public Map<String, Object> all() {
        return Map.of("courses", courseService.findAll());
    }

    @GetMapping("/{courseId}")
    public Map<String, Object> get(@PathVariable Long courseId) {
        return Map.of("course_info", courseService.get(courseId));
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> create(@AuthenticationPrincipal AuthUser actor,
            @RequestBody CourseRequest body) {
        CourseView course = courseService.create(actor, body);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Course created successfully", "course", course));
    }

    @PatchMapping("/{courseId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> update(@AuthenticationPrincipal AuthUser actor, @PathVariable Long courseId,
            @RequestBody CourseRequest body) {
        courseService.update(actor, courseId, body);
        return Map.of("message", "Course updated successfully");
    }

    @DeleteMapping("/{courseId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> delete(@AuthenticationPrincipal AuthUser actor, @PathVariable Long courseId) {
        courseService.delete(actor, courseId);
        return Map.of("message", "Course deleted successfully");
    }
}
