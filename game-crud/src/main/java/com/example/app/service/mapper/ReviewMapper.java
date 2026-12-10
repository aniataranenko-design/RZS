package com.example.app.service.mapper;

import com.example.app.document.Reply;
import com.example.app.document.Review;
import com.example.app.web.dto.ReplyDto;
import com.example.app.web.dto.ReviewDto;
import org.springframework.stereotype.Component;

/** Перетворення Mongo-документ -> DTO (і назад для вхідних даних робить сервіс). */
@Component
public class ReviewMapper {

    public ReviewDto toDto(Review review) {
        return new ReviewDto(
                review.getId(),
                review.getGameId(),
                review.getAuthor(),
                review.getText(),
                review.getRating(),
                review.getPlaytimeHours(),
                review.getCreatedAt(),
                review.getReplies().stream().map(this::toDto).toList()
        );
    }

    public ReplyDto toDto(Reply reply) {
        return new ReplyDto(reply.getAuthor(), reply.getText(), reply.getCreatedAt());
    }
}
