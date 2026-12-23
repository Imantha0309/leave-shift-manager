package com.example.leaveflow.notification;

public record MailEvent(String to, String subject, String body) {
}
