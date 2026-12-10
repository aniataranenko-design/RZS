package com.example.app.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Вхідний DTO для POST /api/games/{id}/reviews/{reviewId}/replies. */
public record ReplyRequest(
        @NotBlank(message = "author не може бути порожнім")
        String author,

        @NotBlank(message = "text не може бути порожнім")
        @Size(max = 1000, message = "text не може бути довшим за 1000 символів")
        String text
) {
}
