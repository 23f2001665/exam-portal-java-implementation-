package com.examportal.notification;

public record OutgoingMail(String to, String subject, String html) {
}
