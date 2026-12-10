package com.example.app.repository;

import com.example.app.document.Reply;
import com.example.app.document.Review;
import com.example.app.repository.mongo.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ІНТЕГРАЦІЙНИЙ тест шару MongoDB: {@code @DataMongoTest} піднімає лише Mongo-частину Spring
 * (без веб-шару й без PostgreSQL), а реальну MongoDB дає Testcontainers.
 * {@code @ServiceConnection} сам підставляє адресу контейнера в spring.data.mongodb.* —
 * ручний {@code @DynamicPropertySource} не потрібен.
 * <p>
 * Автономність: {@code @BeforeEach deleteAll()} — кожен тест сам готує колекцію.
 */
@DataMongoTest
@Testcontainers
class ReviewRepositoryMongoTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7");

    @Autowired
    private ReviewRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private static Review review(Long gameId, String author, String text, int rating, Instant createdAt) {
        Review r = new Review();
        r.setGameId(gameId);
        r.setAuthor(author);
        r.setText(text);
        r.setRating(rating);
        r.setCreatedAt(createdAt);
        return r;
    }

    // ---------- базовий CRUD ----------

    @Test
    void save_generatesStringId_andFindByIdReturnsSameDocument() {
        Review saved = repository.save(review(1L, "Anna", "Чудова гра", 9, Instant.parse("2025-01-01T10:00:00Z")));

        assertThat(saved.getId()).isNotBlank();   // ObjectId, який згенерувала Mongo

        Review found = repository.findById(saved.getId()).orElseThrow();
        assertThat(found.getGameId()).isEqualTo(1L);
        assertThat(found.getAuthor()).isEqualTo("Anna");
        assertThat(found.getText()).isEqualTo("Чудова гра");
        assertThat(found.getRating()).isEqualTo(9);
        assertThat(found.getCreatedAt()).isEqualTo(Instant.parse("2025-01-01T10:00:00Z"));
    }

    @Test
    void save_existingId_replacesDocument() {
        Review saved = repository.save(review(1L, "Anna", "Було", 5, Instant.now()));
        saved.setText("Стало");
        saved.setRating(8);
        repository.save(saved);

        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findById(saved.getId()).orElseThrow().getText()).isEqualTo("Стало");
    }

    @Test
    void deleteById_removesDocument() {
        Review saved = repository.save(review(1L, "Anna", "Текст", 7, Instant.now()));

        repository.deleteById(saved.getId());

        assertThat(repository.findById(saved.getId())).isEmpty();
        assertThat(repository.count()).isZero();
    }

    @Test
    void findById_unknownId_returnsEmpty() {
        assertThat(repository.findById("000000000000000000000000")).isEmpty();
    }

    // ---------- похідні запити ----------

    @Test
    void findByGameIdOrderByCreatedAtDesc_returnsOnlyThatGame_newestFirst() {
        repository.save(review(1L, "A", "найстаріший", 5, Instant.parse("2025-01-01T10:00:00Z")));
        repository.save(review(1L, "B", "найновіший", 8, Instant.parse("2025-03-01T10:00:00Z")));
        repository.save(review(1L, "C", "середній", 7, Instant.parse("2025-02-01T10:00:00Z")));
        repository.save(review(2L, "D", "інша гра", 9, Instant.parse("2025-04-01T10:00:00Z")));

        List<Review> result = repository.findByGameIdOrderByCreatedAtDesc(1L);

        assertThat(result).extracting(Review::getText)
                .containsExactly("найновіший", "середній", "найстаріший");
    }

    @Test
    void findByGameId_noReviews_returnsEmptyList() {
        assertThat(repository.findByGameIdOrderByCreatedAtDesc(42L)).isEmpty();
    }

    @Test
    void countByGameId_andDeleteByGameId_touchOnlyThatGame() {
        repository.save(review(1L, "A", "x", 5, Instant.now()));
        repository.save(review(1L, "B", "y", 6, Instant.now()));
        repository.save(review(2L, "C", "z", 7, Instant.now()));

        assertThat(repository.countByGameId(1L)).isEqualTo(2);

        long deleted = repository.deleteByGameId(1L);

        assertThat(deleted).isEqualTo(2);
        assertThat(repository.countByGameId(1L)).isZero();
        assertThat(repository.countByGameId(2L)).isEqualTo(1);
    }

    // ---------- самостійна: вкладені документи ----------

    @Test
    void nestedReplies_arePersistedInsideTheDocument() {
        Review r = review(1L, "Anna", "Текст", 8, Instant.now());
        r.getReplies().add(new Reply("Bohdan", "Згоден", Instant.parse("2025-05-01T10:00:00Z")));
        r.getReplies().add(new Reply("Olena", "А я ні", Instant.parse("2025-05-02T10:00:00Z")));
        Review saved = repository.save(r);

        Review found = repository.findById(saved.getId()).orElseThrow();

        assertThat(found.getReplies()).extracting(Reply::getAuthor).containsExactly("Bohdan", "Olena");
        assertThat(found.getReplies().get(0).getText()).isEqualTo("Згоден");
    }

    @Test
    void findByRepliesAuthor_queriesByNestedField() {
        Review withBohdan = review(1L, "Anna", "перший", 8, Instant.now());
        withBohdan.getReplies().add(new Reply("Bohdan", "ок", Instant.now()));
        Review withOlena = review(1L, "Ivan", "другий", 6, Instant.now());
        withOlena.getReplies().add(new Reply("Olena", "ок", Instant.now()));
        Review noReplies = review(2L, "Petro", "третій", 9, Instant.now());
        repository.saveAll(List.of(withBohdan, withOlena, noReplies));

        List<Review> result = repository.findByRepliesAuthor("Bohdan");

        assertThat(result).extracting(Review::getText).containsExactly("перший");
        assertThat(repository.findByRepliesAuthor("Nobody")).isEmpty();
    }
}
