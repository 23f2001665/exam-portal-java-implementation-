package com.examportal.user;

public final class UserRequests {

    private UserRequests() {
    }

    public record Login(String email, String password) {
    }

    public record Register(String email, String password, String firstName, String lastName) {
    }

    /** {@code department} is honoured only when an admin edits a user. */
    public record UpdateProfile(String firstName, String lastName, String phone, String department) {
    }

    public record CreateExaminer(String email, String password, String firstName, String lastName,
            String department, String phone) {
    }
}
