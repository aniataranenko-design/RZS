package com.example.app.repository.jpa;

import com.example.app.domain.Game;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Spring Data репозиторій. Реалізацію (SQL) Spring генерує сам під час запуску.
 * Від JpaRepository вже маємо findAll/findById/save/deleteById/existsById/deleteAll,
 * а також {@code findAll(Pageable)}, що повертає {@link Page}.
 */
public interface GameJpaRepository extends JpaRepository<Game, Long> {

    /**
     * ПОХІДНИЙ метод (derived query): Spring розбирає назву методу і будує запит
     * {@code SELECT g FROM Game g WHERE UPPER(g.genre) = UPPER(?1)} + LIMIT/OFFSET/ORDER BY з Pageable
     * + окремий count-запит для totalElements.
     */
    Page<Game> findByGenreIgnoreCase(String genre, Pageable pageable);

    /**
     * Читання SQL-подання (VIEW) нативним запитом. nativeQuery = true — це «справжній» SQL
     * PostgreSQL, а не JPQL. Кожен рядок приходить як Object[] {id, title, genre, price, cover_url}.
     */
    @Query(value = "SELECT id, title, genre, price, cover_url FROM games_on_sale ORDER BY price",
            nativeQuery = true)
    List<Object[]> findOnSaleView();

    /** Виклик збереженої функції, яку створила міграція 003. Повертає одне число. */
    @Query(value = "SELECT count_games_by_genre(:genre)", nativeQuery = true)
    long countByGenreFunction(@Param("genre") String genre);
}
