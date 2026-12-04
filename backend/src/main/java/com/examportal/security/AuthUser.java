package com.examportal.security;

import java.io.Serializable;

import com.examportal.user.UserRole;

/** The authenticated principal stored in the HTTP session. */
public record AuthUser(Long id, String email, UserRole role) implements Serializable {

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean isExaminer() {
        return role == UserRole.EXAMINER;
    }

    public boolean isStudent() {
        return role == UserRole.STUDENT;
    }
}
