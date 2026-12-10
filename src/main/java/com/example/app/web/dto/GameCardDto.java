package com.example.app.web.dto;

import java.math.BigDecimal;

/** Коротке представлення гри для переліку (картка). */
public record GameCardDto(
        Long id,
        String title,
        String genre,
        BigDecimal price,
        String coverUrl
) {
}
