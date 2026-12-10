package com.example.app.repository.mongo;

import com.example.app.document.Review;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

/**
 * Репозиторій колекції {@code reviews}. Реалізацію Spring Data генерує сам.
 * <p>
 * Готові CRUD-методи ({@code save, findById, findAll, deleteById, count ...}) успадковано
 * від {@link MongoRepository}. Нижче — похідні (derived) запити: Spring розбирає ІМ'Я методу
 * й будує Mongo-запит.
 */
public interface ReviewRepository extends MongoRepository<Review, String> {

    /** {gameId: ?0} + сортування {createdAt: -1} → відгуки гри, найновіші першими. */
    List<Review> findByGameIdOrderByCreatedAtDesc(Long gameId);

    /** Запит по ВКЛАДЕНОМУ полю: {"replies.author": ?0} — відгуки, на які відповідав цей автор. */
    List<Review> findByRepliesAuthor(String author);

    long countByGameId(Long gameId);

    /** Видалення всіх відгуків гри (каскад при видаленні гри з Postgres). Повертає кількість видалених. */
    long deleteByGameId(Long gameId);
}
