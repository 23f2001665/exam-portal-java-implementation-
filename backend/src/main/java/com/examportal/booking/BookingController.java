package com.examportal.booking;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final BookingSearch bookingSearch;

    public BookingController(BookingService bookingService, BookingSearch bookingSearch) {
        this.bookingService = bookingService;
        this.bookingSearch = bookingSearch;
    }

    @PostMapping("/create")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Map<String, Object>> create(@AuthenticationPrincipal AuthUser student,
            @RequestBody BookingRequests.ChooseSlot body) {
        Booking booking = bookingService.create(student, body.slotId());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "message", "Booking created successfully",
                "booking_info", BookingView.from(booking)));
    }

    @PatchMapping("/{bookingId}")
    @PreAuthorize("hasAnyRole('STUDENT', 'ADMIN')")
    public Map<String, Object> changeStatus(@AuthenticationPrincipal AuthUser user, @PathVariable Long bookingId,
            @RequestBody BookingRequests.ChangeStatus body) {
        Booking booking = bookingService.changeStatus(user, bookingId, body.status());
        return Map.of("message", "Booking updated successfully", "booking_info", BookingView.from(booking));
    }

    @PostMapping("/{bookingId}/reschedule")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> reschedule(@AuthenticationPrincipal AuthUser admin, @PathVariable Long bookingId,
            @RequestBody BookingRequests.ChooseSlot body) {
        Booking booking = bookingService.reschedule(admin, bookingId, body.slotId());
        return Map.of("message", "Booking rescheduled successfully", "booking_info", BookingView.from(booking));
    }

    @GetMapping("/all")
    public Map<String, Object> all(@AuthenticationPrincipal AuthUser user) {
        return Map.of("bookings", bookingService.findVisibleTo(user).stream().map(BookingView::from).toList());
    }

    @GetMapping("/search")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> search(@RequestParam(required = false) String q,
            @RequestParam(required = false) String status) {
        return Map.of("bookings", bookingSearch.search(q, status));
    }

    @GetMapping("/{bookingId}")
    public Map<String, Object> get(@AuthenticationPrincipal AuthUser user, @PathVariable Long bookingId) {
        return Map.of("booking_info", BookingView.from(bookingService.getVisibleTo(user, bookingId)));
    }

    @GetMapping("/examination/{examinationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'EXAMINER')")
    public Map<String, Object> forExamination(@AuthenticationPrincipal AuthUser user,
            @PathVariable Long examinationId) {
        return Map.of("bookings",
                bookingService.findForExamination(user, examinationId).stream().map(BookingView::from).toList());
    }
}
