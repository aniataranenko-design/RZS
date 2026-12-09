package com.example.app.repository;

import com.example.app.domain.Game;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Контракт сховища ігор. Сервіс залежить САМЕ від цього інтерфейсу (DIP),
 * тому заміна in-memory сховища на PostgreSQL не зачепила ні сервіс, ні контролер.
 * <ul>
 *   <li>{@link InMemoryGameRepository} — Модуль 1, профіль {@code inmemory};</li>
 *   <li>{@link com.example.app.repository.jpa.JpaGameRepositoryAdapter} — Модуль 2, PostgreSQL (типово).</li>
 * </ul>
 */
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

    // ---------------- Модуль 2 ----------------

    /**
     * ПАГІНОВАНИЙ перелік з опційним фільтром за жанром.
     * Номер/розмір сторінки й сортування несе {@link Pageable}; результат — {@link Page}
     * (вміст сторінки + загальна кількість записів і сторінок).
     *
     * @param genre жанр (без урахування регістру) або {@code null} — без фільтра
     */
    Page<Game> findPage(String genre, Pageable pageable);

    /**
     * ПОВНОТЕКСТОВИЙ пошук за словами (не за підрядком), результати відсортовано за релевантністю.
     * Кілька слів у запиті звужують результат (логічне «І»).
     */
    List<Game> searchFullText(String q);

    /** Рядки SQL-подання (VIEW) {@code games_on_sale} — ігри дешевші за 500 грн. */
    List<OnSaleRow> findOnSale();

    /** Результат збереженої функції {@code count_games_by_genre(text)}. */
    long countByGenreFunction(String genre);

    /** Рядок подання «ігри зі знижкою» (рівно ті колонки, які віддає VIEW). */
    record OnSaleRow(Long id, String title, String genre, BigDecimal price, String coverUrl, String developer) {
    }
}
