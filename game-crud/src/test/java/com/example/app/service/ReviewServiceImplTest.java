package com.example.app.service;

import com.example.app.document.Review;
import com.example.app.domain.Developer;
import com.example.app.domain.Game;
import com.example.app.exception.GameNotFoundException;
import com.example.app.exception.ReviewNotFoundException;
import com.example.app.repository.GameRepository;
import com.example.app.repository.mongo.ReviewRepository;
import com.example.app.service.mapper.ReviewMapper;
import com.example.app.web.dto.ReplyRequest;
import com.example.app.web.dto.ReviewDto;
import com.example.app.web.dto.ReviewRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * МОДУЛЬНИЙ тест ReviewServiceImpl: без Spring і без баз — обидва репозиторії (Mongo і Postgres) підмінено.
 * Головне, що перевіряємо: сервіс ЗАВЖДИ питає Postgres, чи існує гра, перш ніж торкнутись Mongo.
 */
class ReviewServiceImplTest {

    private ReviewRepository reviews;
    private GameRepository games;
    private ReviewServiceImpl service;

    @BeforeEach
    void setUp() {
        reviews = mock(ReviewRepository.class);
        games = mock(GameRepository.class);
        service = new ReviewServiceImpl(reviews, games, new ReviewMapper());
    }

    private static Game game(Long id) {
        return new Game(id, "Hades", new Developer(null, "Supergiant"), 2020, "Roguelike", "PC",
                new BigDecimal("349.00"), 9.2, "/cover.jpg");
    }

    private static Review stored(String id, Long gameId) {
        Review r = new Review();
        r.setId(id);
        r.setGameId(gameId);
        r.setAuthor("Anna");
        r.setText("Текст");
        r.setRating(8);
        r.setCreatedAt(Instant.parse("2025-01-01T10:00:00Z"));
        return r;
    }

    private void gameExists(Long id) {
        when(games.findById(id)).thenReturn(Optional.of(game(id)));
    }

    // ---------- create ----------

    @Test
    void create_existingGame_savesReviewWithGameIdAndTimestamp() {
        gameExists(1L);
        when(reviews.save(any(Review.class))).thenAnswer(inv -> {
            Review r = inv.getArgument(0);
            r.setId("abc123");
            return r;
        });

        ReviewDto dto = service.create(1L, new ReviewRequest("  Anna ", " Чудова гра ", 9, 30));

        ArgumentCaptor<Review> captor = ArgumentCaptor.forClass(Review.class);
        verify(reviews).save(captor.capture());
        Review saved = captor.getValue();
        assertThat(saved.getGameId()).isEqualTo(1L);
        assertThat(saved.getAuthor()).isEqualTo("Anna");          // обрізано пробіли
        assertThat(saved.getText()).isEqualTo("Чудова гра");
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(dto.id()).isEqualTo("abc123");
        assertThat(dto.rating()).isEqualTo(9);
        assertThat(dto.playtimeHours()).isEqualTo(30);
        assertThat(dto.replies()).isEmpty();
    }

    @Test
    void create_missingGame_throwsGameNotFound_andNeverTouchesMongo() {
        when(games.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(999L, new ReviewRequest("Anna", "Текст", 5, null)))
                .isInstanceOf(GameNotFoundException.class)
                .hasMessageContaining("999");

        verify(reviews, never()).save(any());
    }

    // ---------- findByGame ----------

    @Test
    void findByGame_returnsMappedReviewsInRepositoryOrder() {
        gameExists(1L);
        when(reviews.findByGameIdOrderByCreatedAtDesc(1L))
                .thenReturn(List.of(stored("2", 1L), stored("1", 1L)));

        List<ReviewDto> result = service.findByGame(1L);

        assertThat(result).extracting(ReviewDto::id).containsExactly("2", "1");
    }

    @Test
    void findByGame_missingGame_throwsGameNotFound() {
        when(games.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findByGame(5L)).isInstanceOf(GameNotFoundException.class);

        verify(reviews, never()).findByGameIdOrderByCreatedAtDesc(any());
    }

    // ---------- delete ----------

    @Test
    void delete_existingReviewOfThisGame_deletesIt() {
        gameExists(1L);
        Review r = stored("r1", 1L);
        when(reviews.findById("r1")).thenReturn(Optional.of(r));

        service.delete(1L, "r1");

        verify(reviews).delete(r);
    }

    @Test
    void delete_reviewBelongsToAnotherGame_throwsReviewNotFound() {
        gameExists(1L);
        when(reviews.findById("r1")).thenReturn(Optional.of(stored("r1", 2L)));

        assertThatThrownBy(() -> service.delete(1L, "r1")).isInstanceOf(ReviewNotFoundException.class);

        verify(reviews, never()).delete(any(Review.class));
    }

    @Test
    void delete_missingReview_throwsReviewNotFound() {
        gameExists(1L);
        when(reviews.findById("nope")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(1L, "nope"))
                .isInstanceOf(ReviewNotFoundException.class)
                .hasMessageContaining("nope");
    }

    @Test
    void delete_missingGame_throwsGameNotFound() {
        when(games.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(7L, "r1")).isInstanceOf(GameNotFoundException.class);
    }

    // ---------- вкладені відповіді ----------

    @Test
    void addReply_appendsNestedDocument_andSavesWholeReview() {
        gameExists(1L);
        when(reviews.findById("r1")).thenReturn(Optional.of(stored("r1", 1L)));
        when(reviews.save(any(Review.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviewDto dto = service.addReply(1L, "r1", new ReplyRequest("Bohdan", "Згоден"));

        assertThat(dto.replies()).hasSize(1);
        assertThat(dto.replies().get(0).author()).isEqualTo("Bohdan");
        assertThat(dto.replies().get(0).createdAt()).isNotNull();
    }

    @Test
    void findByReplyAuthor_blank_returnsEmptyWithoutQuery() {
        assertThat(service.findByReplyAuthor("  ")).isEmpty();
        assertThat(service.findByReplyAuthor(null)).isEmpty();

        verify(reviews, never()).findByRepliesAuthor(any());
    }

    @Test
    void findByReplyAuthor_delegatesToRepository() {
        when(reviews.findByRepliesAuthor("Bohdan")).thenReturn(List.of(stored("r1", 1L)));

        assertThat(service.findByReplyAuthor(" Bohdan ")).hasSize(1);
    }

    // ---------- каскад ----------

    @Test
    void deleteAllByGame_delegatesToRepository() {
        when(reviews.deleteByGameId(1L)).thenReturn(3L);

        assertThat(service.deleteAllByGame(1L)).isEqualTo(3L);
    }
}
