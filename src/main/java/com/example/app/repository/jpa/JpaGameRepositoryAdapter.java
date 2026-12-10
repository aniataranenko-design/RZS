package com.example.app.repository.jpa;

import com.example.app.domain.Game;
import com.example.app.repository.GameRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * АДАПТЕР: реалізує НАШ контракт {@link GameRepository}, делегуючи виклики у Spring Data
 * {@link GameJpaRepository}. Завдяки цьому сервіс і контролер не знають, що під ними тепер
 * PostgreSQL — змінилася лише реалізація репозиторію (Dependency Inversion Principle).
 */
@Repository
@Primary
@Profile("!inmemory")
public class JpaGameRepositoryAdapter implements GameRepository {

    private final GameJpaRepository jpa;

    public JpaGameRepositoryAdapter(GameJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Game> findAll() {
        // порядок у БД не гарантований — фіксуємо його, як було в in-memory (за id)
        return jpa.findAll(Sort.by("id"));
    }

    @Override
    public Optional<Game> findById(Long id) {
        return jpa.findById(id);
    }

    @Override
    public Game save(Game entity) {
        return jpa.save(entity);   // id == null → INSERT, інакше → UPDATE
    }

    @Override
    public boolean deleteById(Long id) {
        if (!jpa.existsById(id)) {
            return false;
        }
        jpa.deleteById(id);
        return true;
    }

    @Override
    public void deleteAll() {
        jpa.deleteAllInBatch();   // один DELETE замість по одному на кожен рядок
    }

    @Override
    public Page<Game> findPage(String genre, Pageable pageable) {
        return genre == null
                ? jpa.findAll(pageable)
                : jpa.findByGenreIgnoreCase(genre, pageable);
    }

    @Override
    public List<OnSaleRow> findOnSale() {
        return jpa.findOnSaleView().stream()
                .map(r -> new OnSaleRow(
                        ((Number) r[0]).longValue(),
                        (String) r[1],
                        (String) r[2],
                        (BigDecimal) r[3],
                        (String) r[4]))
                .toList();
    }

    @Override
    public long countByGenreFunction(String genre) {
        return jpa.countByGenreFunction(genre);
    }
}
