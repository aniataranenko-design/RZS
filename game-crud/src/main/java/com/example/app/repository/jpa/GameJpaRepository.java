package com.example.app.repository.jpa;

import com.example.app.domain.Game;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data репозиторій. Реалізацію (SQL) Spring генерує сам під час запуску.
 * Від JpaRepository вже маємо findAll/findById/save/deleteById/existsById/deleteAll,
 * а також {@code findAll(Pageable)}, що повертає {@link Page}.
 * <p>
 * ПЗ 2.5: у {@link Game} зв'язок {@code developer} — LAZY. Усі методи, що віддають ігри в мапер
 * (він читає назву студії), позначені {@code @EntityGraph(attributePaths = "developer")}:
 * Hibernate бере гру і студію ОДНИМ запитом з JOIN, тож N+1 немає.
 */
public interface GameJpaRepository extends JpaRepository<Game, Long> {

    /** Перевизначаємо стандартний метод лише щоб навісити на нього @EntityGraph. */
    @Override
    @EntityGraph(attributePaths = {"developer"})
    Page<Game> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"developer"})
    List<Game> findAll(Sort sort);

    @Override
    @EntityGraph(attributePaths = {"developer"})
    Optional<Game> findById(Long id);

    /**
     * ПОХІДНИЙ метод (derived query): Spring розбирає назву методу і будує запит
     * {@code SELECT g FROM Game g WHERE UPPER(g.genre) = UPPER(?1)} + LIMIT/OFFSET/ORDER BY з Pageable
     * + окремий count-запит для totalElements.
     */
    @EntityGraph(attributePaths = {"developer"})
    Page<Game> findByGenreIgnoreCase(String genre, Pageable pageable);

    /** Завантаження пачки ігор за id (одним запитом) разом зі студіями. */
    @EntityGraph(attributePaths = {"developer"})
    List<Game> findByIdIn(Collection<Long> ids);

    /**
     * ПОВНОТЕКСТОВИЙ ПОШУК — нативний SQL, бо в JPQL немає операторів FTS.
     * <ul>
     *   <li>{@code plainto_tsquery('simple', :q)} — сирий текст користувача → tsquery
     *       (слова нормалізуються й сполучаються логічним «І»; спецсимволи tsquery не небезпечні);</li>
     *   <li>{@code @@} — «tsvector відповідає tsquery» (використовує GIN-індекс);</li>
     *   <li>{@code ts_rank} — оцінка релевантності; сортуємо за спаданням (слово в назві — вага A —
     *       дає вищу оцінку, ніж у студії/жанрі — вага B); {@code id} — стабільний порядок за рівної оцінки.</li>
     * </ul>
     * Повертаємо лише id у порядку релевантності: нативний запит не вміє @EntityGraph, тож самі ігри
     * (разом зі студіями) адаптер довантажує другим запитом {@link #findByIdIn}.
     */
    @Query(value = """
            SELECT id FROM games
            WHERE search_vector @@ plainto_tsquery('simple', :q)
            ORDER BY ts_rank(search_vector, plainto_tsquery('simple', :q)) DESC, id
            """, nativeQuery = true)
    List<Long> searchIdsFullText(@Param("q") String q);

    /**
     * Читання SQL-подання (VIEW) нативним запитом. nativeQuery = true — це «справжній» SQL
     * PostgreSQL, а не JPQL. Кожен рядок приходить як Object[] {id, title, genre, price, cover_url, developer}.
     */
    @Query(value = "SELECT id, title, genre, price, cover_url, developer FROM games_on_sale ORDER BY price",
            nativeQuery = true)
    List<Object[]> findOnSaleView();

    /** Виклик збереженої функції, яку створила міграція 003. Повертає одне число. */
    @Query(value = "SELECT count_games_by_genre(:genre)", nativeQuery = true)
    long countByGenreFunction(@Param("genre") String genre);
}
