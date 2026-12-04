package com.examportal.course;

import java.io.Serializable;

public record CourseView(Long id, String code, String name, String description, CourseStatus status)
        implements Serializable {

    public static CourseView from(Course course) {
        return new CourseView(course.getId(), course.getCode(), course.getName(), course.getDescription(),
                course.getStatus());
    }
}
