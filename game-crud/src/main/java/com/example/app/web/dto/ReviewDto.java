package com.example.app.web.dto;

import java.time.Instant;
import java.util.List;

/**
 * Відгук у відповіді API. Назовні віддаємо DTO, а не Mongo-документ {@code Review}:
 * контракт API не залежить від того, як дані лежать у базі.
 */
public record ReviewDto(
        String id,
        Long gameId,
        String author,
        String text,
        int rating,
        Integer playtimeHours,
        Instant createdAt,
        List<ReplyDto> replies
) {
}
