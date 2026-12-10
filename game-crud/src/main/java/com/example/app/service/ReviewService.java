package com.example.app.service;

import com.example.app.web.dto.ReplyRequest;
import com.example.app.web.dto.ReviewDto;
import com.example.app.web.dto.ReviewRequest;

import java.util.List;

/** Відгуки на ігри (колекція в MongoDB). Усі методи з gameId спершу перевіряють, що гра існує в PostgreSQL. */
public interface ReviewService {

    /** Додати відгук. 404 (GameNotFoundException), якщо гри немає. */
    ReviewDto create(Long gameId, ReviewRequest request);

    /** Відгуки гри, найновіші першими. 404, якщо гри немає. */
    List<ReviewDto> findByGame(Long gameId);

    /** Видалити відгук. 404, якщо немає гри або відгуку (відгук має належати саме цій грі). */
    void delete(Long gameId, String reviewId);

    /** Самостійна: додати відповідь у вкладений масив replies; повертає оновлений відгук. */
    ReviewDto addReply(Long gameId, String reviewId, ReplyRequest request);

    /** Самостійна: відгуки, у яких є відповідь цього автора (запит по вкладеному полю). */
    List<ReviewDto> findByReplyAuthor(String author);

    /** Каскад: видалити всі відгуки гри (викликається при видаленні гри). */
    long deleteAllByGame(Long gameId);
}
