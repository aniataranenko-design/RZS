package com.example.app.repository.jpa;

import com.example.app.domain.Developer;
import com.example.app.domain.Game;
import com.example.app.repository.GameRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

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
    private final DeveloperJpaRepository developers;

    public JpaGameRepositoryAdapter(GameJpaRepository jpa, DeveloperJpaRepository developers) {
        this.jpa = jpa;
        this.developers = developers;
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

    /**
     * @Transactional: «знайти/створити студію» і збереження гри — в ОДНІЙ транзакції та одному
     * persistence-контексті. Тоді студія в грі — звичайний керований об'єкт, а не LAZY-проксі,
     * і мапер після збереження безпечно читає її назву (open-in-view вимкнено).
     */
    @Override
    @Transactional
    public Game save(Game entity) {
        // Сервіс про таблицю developers нічого не знає: він передає гру зі студією «лише за назвою».
        // Тут, у шарі збереження, знаходимо існуючу студію або створюємо нову (find-or-create).
        Developer dev = entity.getDeveloper();
        if (dev != null && dev.getId() == null) {
            entity.setDeveloper(developers.findByName(dev.getName())
                    .orElseGet(() -> developers.save(new Developer(null, dev.getName()))));
        }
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
    @Transactional
    public void deleteAll() {
        jpa.deleteAllInBatch();          // один DELETE замість по одному на кожен рядок
        developers.deleteAllInBatch();   // спершу ігри (FK), потім студії
    }

    @Override
    public Page<Game> findPage(String genre, Pageable pageable) {
        return genre == null
                ? jpa.findAll(pageable)
                : jpa.findByGenreIgnoreCase(genre, pageable);
    }

    @Override
    public List<Game> searchFullText(String q) {
        // 1) нативний запит дає id у порядку релевантності (ts_rank)
        List<Long> ids = jpa.searchIdsFullText(q);
        if (ids.isEmpty()) {
            return List.of();
        }
        // 2) одним запитом (з JOIN студії) довантажуємо самі ігри і виставляємо їх у порядку з кроку 1
        Map<Long, Game> byId = jpa.findByIdIn(ids).stream()
                .collect(Collectors.toMap(Game::getId, Function.identity()));
        return ids.stream().map(byId::get).toList();
    }

    @Override
    public List<OnSaleRow> findOnSale() {
        return jpa.findOnSaleView().stream()
                .map(r -> new OnSaleRow(
                        ((Number) r[0]).longValue(),
                        (String) r[1],
                        (String) r[2],
                        (BigDecimal) r[3],
                        (String) r[4],
                        (String) r[5]))
                .toList();
    }

    @Override
    public long countByGenreFunction(String genre) {
        return jpa.countByGenreFunction(genre);
    }
}
