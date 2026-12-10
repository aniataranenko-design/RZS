package com.example.app.web;

import com.example.app.service.ReviewService;
import com.example.app.web.dto.ReplyRequest;
import com.example.app.web.dto.ReviewDto;
import com.example.app.web.dto.ReviewRequest;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Під-ресурс «відгуки гри»: /api/games/{gameId}/reviews. Дані — з MongoDB, а сама гра — з PostgreSQL.
 * Контролер тонкий: валідація (@Valid) і HTTP-коди; уся логіка — в сервісі.
 */
@RestController
@RequestMapping("/api")
@Profile("!inmemory")
public class ReviewController {

    private final ReviewService service;

    public ReviewController(ReviewService service) {
        this.service = service;
    }

    /** POST /api/games/{gameId}/reviews → 201 / 404 (гри немає) / 400 (невалідне тіло). */
    @PostMapping("/games/{gameId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto create(@PathVariable Long gameId, @Valid @RequestBody ReviewRequest request) {
        return service.create(gameId, request);
    }

    /** GET /api/games/{gameId}/reviews → 200, найновіші першими / 404. */
    @GetMapping("/games/{gameId}/reviews")
    public List<ReviewDto> list(@PathVariable Long gameId) {
        return service.findByGame(gameId);
    }

    /** DELETE /api/games/{gameId}/reviews/{reviewId} → 204 / 404. */
    @DeleteMapping("/games/{gameId}/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long gameId, @PathVariable String reviewId) {
        service.delete(gameId, reviewId);
    }

    /** Самостійна: POST /api/games/{gameId}/reviews/{reviewId}/replies → 201 + оновлений відгук. */
    @PostMapping("/games/{gameId}/reviews/{reviewId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto addReply(@PathVariable Long gameId, @PathVariable String reviewId,
                              @Valid @RequestBody ReplyRequest request) {
        return service.addReply(gameId, reviewId, request);
    }

    /** Самостійна: GET /api/reviews/search?replyAuthor=Anna — запит по вкладеному полю replies.author. */
    @GetMapping("/reviews/search")
    public List<ReviewDto> searchByReplyAuthor(@RequestParam String replyAuthor) {
        return service.findByReplyAuthor(replyAuthor);
    }
}
