package com.example.app.web.dto;

import java.time.Instant;

/** Відповідь на відгук у відповіді API. */
public record ReplyDto(String author, String text, Instant createdAt) {
}
