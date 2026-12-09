package com.example.app.web.dto;

import java.math.BigDecimal;

/**
 * Коротке представлення гри для переліку (картка).
 * ПЗ 2.5: додано {@code developer} (назва студії) — перелік тепер ЧИТАЄ зв'язок Game → Developer,
 * саме тому без {@code @EntityGraph} він породжував би N+1 запитів.
 */
public record GameCardDto(
        Long id,
        String title,
        String developer,
        String genre,
        BigDecimal price,
        String coverUrl
) {
}
