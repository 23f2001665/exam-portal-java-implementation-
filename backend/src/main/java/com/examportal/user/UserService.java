package com.examportal.user;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.examportal.audit.AuditAction;
import com.examportal.audit.AuditService;
import com.examportal.common.ApiException;
import com.examportal.common.DbEnum;
import com.examportal.common.Inputs;
import com.examportal.security.AuthUser;

@Service
public class UserService {

    private static final int MIN_PASSWORD_LENGTH = 6;
    private static final String ENTITY = "user";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, AuditService audit) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    /**
     * Verifies the credentials. Deliberately not transactional: a failed attempt must still leave
     * its audit row behind.
     */
    public User authenticate(UserRequests.Login request) {
        String email = Inputs.email(request.email());
        String password = request.password();
        if (email == null || password == null || password.isEmpty()) {
            throw ApiException.badRequest("Email and password are required");
        }

        User user = users.findByEmail(email).orElse(null);
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            audit.recordAnonymous(email, AuditAction.LOGIN_FAILURE, "Invalid email or password");
            throw ApiException.unauthorized("Invalid email or password");
        }
        if (!user.isActive()) {
            audit.recordAnonymous(email, AuditAction.LOGIN_FAILURE, "Account is inactive");
            throw ApiException.forbidden("User account is inactive");
        }

        audit.record(toAuthUser(user), AuditAction.LOGIN_SUCCESS, ENTITY, user.getId(), null);
        return user;
    }

    @Transactional
    public User register(UserRequests.Register request) {
        String email = Inputs.email(request.email());
        String firstName = Inputs.clean(request.firstName());
        if (email == null || request.password() == null || request.password().isEmpty() || firstName == null) {
            throw ApiException.badRequest("Email, password, and first name are required");
        }
        requireValidEmail(email);
        requireStrongEnough(request.password());
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("Email already registered");
        }

        User user = users.save(new User(email, passwordEncoder.encode(request.password()), firstName,
                Inputs.clean(request.lastName()), UserRole.STUDENT));
        audit.record(toAuthUser(user), AuditAction.USER_REGISTERED, ENTITY, user.getId(), null);
        return user;
    }

    @Transactional
    public User createExaminer(AuthUser actor, UserRequests.CreateExaminer request) {
        String email = Inputs.email(request.email());
        String firstName = Inputs.clean(request.firstName());
        if (email == null || request.password() == null || request.password().isEmpty() || firstName == null) {
            throw ApiException.badRequest("Email, password, and first name are required");
        }
        requireValidEmail(email);
        requireStrongEnough(request.password());
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("User with this email already exists");
        }

        User user = new User(email, passwordEncoder.encode(request.password()), firstName,
                Inputs.clean(request.lastName()), UserRole.EXAMINER);
        user.setDepartment(Inputs.clean(request.department()));
        user.setPhone(validPhone(request.phone()));
        users.save(user);
        audit.record(actor, AuditAction.EXAMINER_CREATED, ENTITY, user.getId(), email);
        return user;
    }

    /** Lists users, optionally narrowed to a role and to those whose name or email contains {@code query}. */
    @Transactional(readOnly = true)
    public List<User> search(String query, String role) {
        Specification<User> filter = Specification.allOf();
        String text = Inputs.clean(query);
        if (text != null) {
            String pattern = Inputs.likePattern(text);
            filter = filter.and((root, q, cb) -> cb.or(
                    cb.like(cb.lower(root.get("email")), pattern, '\\'),
                    cb.like(cb.lower(cb.concat(cb.concat(root.get("firstName"), " "),
                            cb.coalesce(root.get("lastName"), ""))), pattern, '\\')));
        }
        if (Inputs.clean(role) != null) {
            UserRole wanted = DbEnum.parse(UserRole.class, role)
                    .orElseThrow(() -> ApiException.badRequest("Invalid role value"));
            filter = filter.and((root, q, cb) -> cb.equal(root.get("role"), wanted));
        }
        return users.findAll(filter, Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public User get(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
    }

    @Transactional
    public User updateProfile(AuthUser actor, Long id, UserRequests.UpdateProfile request) {
        User user = get(id);
        String firstName = Inputs.clean(request.firstName());
        if (firstName != null) {
            user.setFirstName(firstName);
        }
        // For the optional fields an empty string clears the value and an absent field leaves it alone.
        if (request.lastName() != null) {
            user.setLastName(Inputs.clean(request.lastName()));
        }
        if (request.phone() != null) {
            user.setPhone(validPhone(request.phone()));
        }
        if (request.department() != null && actor.isAdmin()) {
            user.setDepartment(Inputs.clean(request.department()));
        }
        audit.record(actor, AuditAction.USER_UPDATED, ENTITY, id, null);
        return user;
    }

    @Transactional
    public void setActive(AuthUser actor, Long id, boolean active) {
        User user = get(id);
        if (!active && user.getRole() == UserRole.ADMIN) {
            throw ApiException.forbidden("Cannot deactivate an admin user");
        }
        user.setActive(active);
        audit.record(actor, active ? AuditAction.USER_ACTIVATED : AuditAction.USER_DEACTIVATED, ENTITY, id,
                user.getEmail());
    }

    public static AuthUser toAuthUser(User user) {
        return new AuthUser(user.getId(), user.getEmail(), user.getRole());
    }

    private static String validPhone(String phone) {
        String cleaned = Inputs.clean(phone);
        if (cleaned != null && !cleaned.matches("\\+?[0-9 ()-]{6,31}")) {
            throw ApiException.badRequest("Invalid phone number");
        }
        return cleaned;
    }

    private static void requireValidEmail(String email) {
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || email.length() > 255) {
            throw ApiException.badRequest("Invalid email address");
        }
    }

    private static void requireStrongEnough(String password) {
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw ApiException.badRequest("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        // BCrypt only hashes the first 72 bytes; reject longer input instead of silently truncating it.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest("Password must be at most 72 bytes");
        }
    }
}
