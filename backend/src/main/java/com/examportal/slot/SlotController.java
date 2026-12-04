package com.examportal.slot;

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
import com.examportal.user.UserView;

@RestController
@RequestMapping("/slots")
public class SlotController {

    private final SlotService slotService;

    public SlotController(SlotService slotService) {
        this.slotService = slotService;
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('EXAMINER')")
    public ResponseEntity<Map<String, Object>> create(@AuthenticationPrincipal AuthUser examiner,
            @RequestBody SlotRequest body) {
        Slot slot = slotService.create(examiner, body);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Examination slot created successfully",
                "slot_info", SlotView.from(slot)));
    }

    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('ADMIN', 'EXAMINER')")
    public Map<String, Object> all(@AuthenticationPrincipal AuthUser user) {
        return Map.of("slots", slotService.findVisibleTo(user).stream().map(SlotView::from).toList());
    }

    @GetMapping("/examination/{examinationId}")
    public Map<String, Object> forExamination(@AuthenticationPrincipal AuthUser user,
            @PathVariable Long examinationId) {
        return Map.of("slots", slotService.findForExamination(user, examinationId));
    }

    @GetMapping("/examination/{examinationId}/booked_students")
    @PreAuthorize("hasAnyRole('ADMIN', 'EXAMINER')")
    public Map<String, Object> bookedStudents(@AuthenticationPrincipal AuthUser user,
            @PathVariable Long examinationId) {
        return Map.of("students",
                slotService.findBookedStudents(user, examinationId).stream().map(UserView::from).toList());
    }

    @PatchMapping("/{slotId}")
    @PreAuthorize("hasRole('EXAMINER')")
    public Map<String, Object> update(@AuthenticationPrincipal AuthUser examiner, @PathVariable Long slotId,
            @RequestBody SlotRequest body) {
        Slot slot = slotService.update(examiner, slotId, body);
        return Map.of("message", "Examination slot updated successfully", "slot_info", SlotView.from(slot));
    }

    @DeleteMapping("/{slotId}")
    @PreAuthorize("hasRole('EXAMINER')")
    public Map<String, Object> delete(@AuthenticationPrincipal AuthUser examiner, @PathVariable Long slotId) {
        slotService.delete(examiner, slotId);
        return Map.of("message", "Examination slot deleted successfully");
    }
}
