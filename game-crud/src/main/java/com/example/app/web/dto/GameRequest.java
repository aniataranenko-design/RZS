package com.example.app.web.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * Вхідний DTO для POST / PUT.
 * Без id — його призначає сервер.
 */
public record GameRequest(
        @NotBlank(message = "title не може бути порожнім")
        String title,

        @NotBlank(message = "developer не може бути порожнім")
        String developer,

        @NotNull(message = "releaseYear обов'язковий")
        @Positive(message = "releaseYear має бути додатним")
        Integer releaseYear,

        @NotBlank(message = "genre не може бути порожнім")
        String genre,

        String platform,

        @PositiveOrZero(message = "price не може бути від'ємною")
        BigDecimal price,

        @DecimalMin(value = "0.0", message = "rating має бути від 0 до 10")
        @DecimalMax(value = "10.0", message = "rating має бути від 0 до 10")
        Double rating,

        String coverUrl
) {
}
