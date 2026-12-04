package com.examportal.user;

import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.examportal.audit.AuditAction;
import com.examportal.audit.AuditService;
import com.examportal.security.AuthUser;

@RestController
public class AuthController {

    private final UserService userService;
    private final AuditService audit;
    private final SecurityContextRepository contextRepository;

    public AuthController(UserService userService, AuditService audit,
            SecurityContextRepository contextRepository) {
        this.userService = userService;
        this.audit = audit;
        this.contextRepository = contextRepository;
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody UserRequests.Login body, HttpServletRequest request,
            HttpServletResponse response) {
        User user = userService.authenticate(body);

        // Start from a fresh session so a pre-login session id can never be reused (session fixation).
        HttpSession existing = request.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        AuthUser principal = UserService.toAuthUser(user);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null,
                List.of(new SimpleGrantedAuthority(principal.role().authority()))));
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);

        return Map.of("message", "Login successful", "user_info", UserView.from(user));
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(@AuthenticationPrincipal AuthUser user, HttpServletRequest request) {
        audit.record(user, AuditAction.LOGOUT, "user", user.id(), null);
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return Map.of("message", "Logout successful");
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody UserRequests.Register body) {
        User user = userService.register(body);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Registration successful", "user_info", UserView.from(user)));
    }

    @GetMapping("/user_info")
    public Map<String, Object> userInfo(@AuthenticationPrincipal AuthUser user) {
        return Map.of("user_info", UserView.from(userService.get(user.id())));
    }

    @PatchMapping("/user_info")
    public Map<String, Object> updateUserInfo(@AuthenticationPrincipal AuthUser user,
            @RequestBody UserRequests.UpdateProfile body) {
        User updated = userService.updateProfile(user, user.id(), body);
        return Map.of("message", "User info updated successfully", "user_info", UserView.from(updated));
    }
}
