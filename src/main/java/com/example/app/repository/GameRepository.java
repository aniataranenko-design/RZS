package com.example.app.repository;

import com.example.app.domain.Game;

import java.util.List;
import java.util.Optional;

/** Контракт сховища ігор. Сервіс залежить саме від інтерфейсу. */
public interface GameRepository {

    List<Game> findAll();

    Optional<Game> findById(Long id);

    /** Якщо id == null — створює новий запис і призначає id; інакше перезаписує існуючий. */
    Game save(Game entity);

    /** @return true, якщо запис існував і був видалений. */
    boolean deleteById(Long id);

    /**
     * Видалити ВСІ записи. Потрібно для ізоляції інтеграційних тестів:
     * кожен тест стартує з порожнього, відомого стану.
     */
    void deleteAll();
}
