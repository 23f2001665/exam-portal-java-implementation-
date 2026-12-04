package com.examportal.user;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UserView(Long id, String email, String firstName, String lastName, UserRole role, String department,
        String phone, @JsonProperty("is_active") boolean active, String fullName) {

    public static UserView from(User user) {
        return new UserView(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(), user.getRole(),
                user.getDepartment(), user.getPhone(), user.isActive(), user.getFullName());
    }
}
