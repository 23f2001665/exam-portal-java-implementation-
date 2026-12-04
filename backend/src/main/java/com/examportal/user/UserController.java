package com.examportal.user;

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
@RequestMapping("/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/all")
    public Map<String, Object> all(@RequestParam(required = false) String q,
            @RequestParam(required = false) String role) {
        return Map.of("users", userService.search(q, role).stream().map(UserView::from).toList());
    }

    @GetMapping("/{userId}")
    public Map<String, Object> get(@PathVariable Long userId) {
        return Map.of("user_info", UserView.from(userService.get(userId)));
    }

    @PatchMapping("/{userId}")
    public Map<String, Object> update(@AuthenticationPrincipal AuthUser actor, @PathVariable Long userId,
            @RequestBody UserRequests.UpdateProfile body) {
        userService.updateProfile(actor, userId, body);
        return Map.of("message", "User updated successfully");
    }

    @PostMapping("/{userId}/deactivate")
    public Map<String, Object> deactivate(@AuthenticationPrincipal AuthUser actor, @PathVariable Long userId) {
        userService.setActive(actor, userId, false);
        return Map.of("message", "User deactivated successfully");
    }

    @PostMapping("/{userId}/activate")
    public Map<String, Object> activate(@AuthenticationPrincipal AuthUser actor, @PathVariable Long userId) {
        userService.setActive(actor, userId, true);
        return Map.of("message", "User activated successfully");
    }

    @PostMapping("/create_examiner")
    public ResponseEntity<Map<String, Object>> createExaminer(@AuthenticationPrincipal AuthUser actor,
            @RequestBody UserRequests.CreateExaminer body) {
        User user = userService.createExaminer(actor, body);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Examiner created successfully", "user", UserView.from(user)));
    }
}
