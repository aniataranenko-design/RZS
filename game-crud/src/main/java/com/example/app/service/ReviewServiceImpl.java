package com.example.app.service;

import com.example.app.document.Reply;
import com.example.app.document.Review;
import com.example.app.exception.GameNotFoundException;
import com.example.app.exception.ReviewNotFoundException;
import com.example.app.repository.GameRepository;
import com.example.app.repository.mongo.ReviewRepository;
import com.example.app.service.mapper.ReviewMapper;
import com.example.app.web.dto.ReplyRequest;
import com.example.app.web.dto.ReviewDto;
import com.example.app.web.dto.ReviewRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Дві бази в одному сервісі (polyglot persistence):
 * гра живе в PostgreSQL ({@link GameRepository}), відгуки — в MongoDB ({@link ReviewRepository}).
 * Зовнішнього ключа між ними немає, тому ПЕРЕД кожною операцією перевіряємо в Postgres,
 * що гра існує — це і є наша «референційна цілісність».
 * <p>
 * Профіль {@code inmemory} працює без баз, тож тут вимкнено.
 */
@Service
@Profile("!inmemory")
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviews;
    private final GameRepository games;
    private final ReviewMapper mapper;

    public ReviewServiceImpl(ReviewRepository reviews, GameRepository games, ReviewMapper mapper) {
        this.reviews = reviews;
        this.games = games;
        this.mapper = mapper;
    }

    @Override
    public ReviewDto create(Long gameId, ReviewRequest request) {
        requireGame(gameId);
        Review review = new Review();
        review.setGameId(gameId);
        review.setAuthor(request.author().trim());
        review.setText(request.text().trim());
        review.setRating(request.rating());
        review.setPlaytimeHours(request.playtimeHours());
        review.setCreatedAt(now());
        return mapper.toDto(reviews.save(review));
    }

    @Override
    public List<ReviewDto> findByGame(Long gameId) {
        requireGame(gameId);
        return reviews.findByGameIdOrderByCreatedAtDesc(gameId).stream().map(mapper::toDto).toList();
    }

    @Override
    public void delete(Long gameId, String reviewId) {
        requireGame(gameId);
        reviews.delete(requireReview(gameId, reviewId));
    }

    @Override
    public ReviewDto addReply(Long gameId, String reviewId, ReplyRequest request) {
        requireGame(gameId);
        Review review = requireReview(gameId, reviewId);
        review.getReplies().add(new Reply(request.author().trim(), request.text().trim(), now()));
        return mapper.toDto(reviews.save(review));   // save на існуючому _id = заміна документа цілком
    }

    @Override
    public List<ReviewDto> findByReplyAuthor(String author) {
        if (author == null || author.isBlank()) {
            return List.of();
        }
        return reviews.findByRepliesAuthor(author.trim()).stream().map(mapper::toDto).toList();
    }

    @Override
    public long deleteAllByGame(Long gameId) {
        return reviews.deleteByGameId(gameId);
    }

    // ---------------- допоміжне ----------------

    private void requireGame(Long gameId) {
        if (games.findById(gameId).isEmpty()) {
            throw new GameNotFoundException(gameId);
        }
    }

    /** Відгук має існувати І належати саме цій грі — інакше 404 (щоб не видаляти чужі відгуки через інший URL). */
    private Review requireReview(Long gameId, String reviewId) {
        return reviews.findById(reviewId)
                .filter(r -> gameId.equals(r.getGameId()))
                .orElseThrow(() -> new ReviewNotFoundException(reviewId));
    }

    /** Mongo зберігає дату з точністю до мілісекунд — обрізаємо одразу, щоб відповідь збігалася з базою. */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MILLIS);
    }
}
