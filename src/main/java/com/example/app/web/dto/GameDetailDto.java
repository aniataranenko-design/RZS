package com.example.app.web.dto;

import java.math.BigDecimal;

/** Повне представлення гри для сторінки деталей. */
public record GameDetailDto(
        Long id,
        String title,
        String developer,
        Integer releaseYear,
        String genre,
        String platform,
        BigDecimal price,
        Double rating,
        String coverUrl
) {
}
