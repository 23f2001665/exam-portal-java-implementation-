package com.examportal.course;

/** Body of both create and update; on update every field is optional. */
public record CourseRequest(String code, String name, String description, String status) {
}
