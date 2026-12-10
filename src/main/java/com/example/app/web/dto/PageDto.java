package com.example.app.web.dto;

import java.util.List;

/**
 * Сторінка результатів для відповіді API.
 * Назовні віддаємо власний вузький контракт, а НЕ Spring-тип {@code Page<T>} цілком
 * (у нього багато службових полів: pageable, sort, first, last, numberOfElements ...).
 *
 * @param content       елементи поточної сторінки
 * @param page          номер поточної сторінки (з 0)
 * @param size          розмір сторінки
 * @param totalElements усього записів (за всіма сторінками)
 * @param totalPages    усього сторінок
 */
public record PageDto<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
