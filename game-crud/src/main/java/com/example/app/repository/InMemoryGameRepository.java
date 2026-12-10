package com.example.app.repository;

import com.example.app.domain.Game;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory реалізація з Модуля 1 (ConcurrentHashMap + AtomicLong).
 * Модуль 2: лишається, але активна ЛИШЕ з профілем {@code inmemory}.
 */
@Repository
@Profile("inmemory")
public class InMemoryGameRepository implements GameRepository {

    private final Map<Long, Game> storage = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public List<Game> findAll() {
        List<Game> result = new ArrayList<>(storage.values());
        result.sort(Comparator.comparing(Game::getId));
        return result;
    }

    @Override
    public Optional<Game> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public Game save(Game entity) {
        if (entity.getId() == null) {
            entity.setId(sequence.incrementAndGet());
        }
        storage.put(entity.getId(), entity);
        return entity;
    }

    @Override
    public boolean deleteById(Long id) {
        return storage.remove(id) != null;
    }

    @Override
    public void deleteAll() {
        storage.clear();
        sequence.set(0); // щоб id після очищення знову йшли 1, 2, 3 ...
    }

    @Override
    public Page<Game> findPage(String genre, Pageable pageable) {
        // фільтруємо, а потім вручну «вирізаємо» сторінку (сортування тут спрощено — за id)
        List<Game> all = findAll().stream()
                .filter(g -> genre == null || genre.equalsIgnoreCase(g.getGenre()))
                .toList();
        int from = (int) Math.min(pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }

    @Override
    public List<Game> searchFullText(String q) {
        // спрощений аналог FTS: усі слова запиту мають зустрітися як ЦІЛІ слова в назві/студії/жанрі/платформі
        List<String> words = tokens(q);
        if (words.isEmpty()) {
            return List.of();
        }
        return findAll().stream()
                .filter(g -> tokens(g.getTitle() + " " + g.getDeveloper().getName() + " "
                        + g.getGenre() + " " + g.getPlatform()).containsAll(words))
                .toList();
    }

    private static List<String> tokens(String text) {
        return java.util.Arrays.stream(text.toLowerCase().split("[^\\p{L}\\p{N}]+"))
                .filter(w -> !w.isEmpty())
                .toList();
    }

    @Override
    public List<OnSaleRow> findOnSale() {
        throw new UnsupportedOperationException("VIEW games_on_sale існує лише в PostgreSQL");
    }

    @Override
    public long countByGenreFunction(String genre) {
        throw new UnsupportedOperationException("Функція count_games_by_genre існує лише в PostgreSQL");
    }
}
