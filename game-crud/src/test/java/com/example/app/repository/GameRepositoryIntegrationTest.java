package com.example.app.repository;

import com.example.app.AbstractIntegrationTest;
import com.example.app.domain.Developer;
import com.example.app.domain.Game;
import com.example.app.repository.jpa.JpaGameRepositoryAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Інтеграційний тест РЕПОЗИТОРНОГО шару проти реального PostgreSQL.
 * Бін {@link GameRepository} — справжній JPA-адаптер, нічого не мокаємо.
 * Автономія: @BeforeEach чистить таблицю, кожен тест сам готує свої записи.
 */
@SpringBootTest
class GameRepositoryIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private GameRepository repository;

    @BeforeEach
    void clear() {
        repository.deleteAll();
    }

    private Game givenGame(String title, String genre, String price) {
        return repository.save(new Game(null, title, new Developer(null, "Studio"), 2020, genre, "PC",
                new BigDecimal(price), 8.0, "/cover.jpg"));
    }

    @Test
    void activeImplementationIsJpaAdapter() {
        // DIP: сервіс отримує той самий інтерфейс, але під ним тепер PostgreSQL
        assertThat(repository).isInstanceOf(JpaGameRepositoryAdapter.class);
    }

    @Test
    void save_assignsIdFromDatabase_andFindByIdReadsIt() {
        Game saved = givenGame("Hades", "Roguelike", "349.00");

        assertThat(saved.getId()).isNotNull();
        assertThat(repository.findById(saved.getId()))
                .get()
                .extracting(Game::getTitle)
                .isEqualTo("Hades");
    }

    @Test
    void findPage_returnsRequestedPageWithTotals() {
        for (int i = 1; i <= 25; i++) {
            givenGame("Game " + i, "RPG", String.valueOf(i * 10));
        }

        Page<Game> page = repository.findPage(null, PageRequest.of(1, 10, Sort.by("id")));

        assertThat(page.getContent()).hasSize(10);
        assertThat(page.getNumber()).isEqualTo(1);
        assertThat(page.getTotalElements()).isEqualTo(25);
        assertThat(page.getTotalPages()).isEqualTo(3);
        assertThat(page.getContent().get(0).getTitle()).isEqualTo("Game 11");
    }

    @Test
    void findPage_sortsByPriceDescending() {
        givenGame("Cheap", "RPG", "100.00");
        givenGame("Expensive", "RPG", "900.00");
        givenGame("Middle", "RPG", "500.00");

        Page<Game> page = repository.findPage(null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));

        assertThat(page.getContent()).extracting(Game::getTitle)
                .containsExactly("Expensive", "Middle", "Cheap");
    }

    @Test
    void findPage_filtersByGenreIgnoringCase_beforePaging() {
        givenGame("Witcher 3", "RPG", "399.00");
        givenGame("Elden Ring", "RPG", "1499.00");
        givenGame("DOOM", "Shooter", "599.00");

        Page<Game> page = repository.findPage("rpg", PageRequest.of(0, 1));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    void deleteById_returnsTrueOnlyForExistingRecord() {
        Game saved = givenGame("Hades", "Roguelike", "349.00");

        assertThat(repository.deleteById(saved.getId())).isTrue();
        assertThat(repository.deleteById(saved.getId())).isFalse();
        assertThat(repository.findById(saved.getId())).isEmpty();
    }

    @Test
    void findOnSale_readsViewWithGamesCheaperThan500() {
        givenGame("Celeste", "Platformer", "299.00");
        givenGame("Elden Ring", "RPG", "1499.00");
        givenGame("Hades", "Roguelike", "349.00");

        List<GameRepository.OnSaleRow> rows = repository.findOnSale();

        // VIEW сортується за ціною
        assertThat(rows).extracting(GameRepository.OnSaleRow::title)
                .containsExactly("Celeste", "Hades");
    }

    @Test
    void countByGenreFunction_countsInsideDatabase() {
        givenGame("A", "RPG", "100.00");
        givenGame("B", "rpg", "200.00");
        givenGame("C", "Shooter", "300.00");

        assertThat(repository.countByGenreFunction("RPG")).isEqualTo(2);
        assertThat(repository.countByGenreFunction("Racing")).isZero();
    }
}
