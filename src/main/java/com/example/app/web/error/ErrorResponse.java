package com.example.app.web.error;

import java.util.List;

/**
 * Єдиний формат відповіді для ВСІХ помилок API.
 *
 * @param status  HTTP-код (404, 400 ...)
 * @param error   стандартна назва статусу ("Not Found", "Bad Request")
 * @param message людське пояснення
 * @param details перелік конкретних проблем (напр. помилки валідації полів); порожній, якщо їх немає
 */
public record ErrorResponse(
        int status,
        String error,
        String message,
        List<String> details
) {
    public static ErrorResponse of(int status, String error, String message) {
        return new ErrorResponse(status, error, message, List.of());
    }
}
