package com.example.app.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Вхідний DTO для POST /api/games/{id}/reviews. id, gameId і createdAt призначає сервер. */
public record ReviewRequest(
        @NotBlank(message = "author не може бути порожнім")
        String author,

        @NotBlank(message = "text не може бути порожнім")
        @Size(max = 2000, message = "text не може бути довшим за 2000 символів")
        String text,

        @NotNull(message = "rating обов'язковий")
        @Min(value = 1, message = "rating має бути від 1 до 10")
        @Max(value = 10, message = "rating має бути від 1 до 10")
        Integer rating,

        @PositiveOrZero(message = "playtimeHours не може бути від'ємним")
        Integer playtimeHours
) {
}
