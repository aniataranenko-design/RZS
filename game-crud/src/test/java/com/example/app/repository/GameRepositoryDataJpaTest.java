package com.example.app.repository;

import com.example.app.domain.Developer;
import com.example.app.domain.Game;
import com.example.app.repository.jpa.GameJpaRepository;
import com.example.app.repository.jpa.JpaGameRepositoryAdapter;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ТЕСТИ РЕПОЗИТОРІЮ НА РІВНІ БАЗИ ДАНИХ (ПЗ 2.5).
 * <ul>
 *   <li>{@code @DataJpaTest} — «зріз» Spring: лише JPA (сутності, Spring Data репозиторії, Liquibase),
 *       без контролерів і сервісів. За замовчуванням підміняє БД на вбудовану in-memory,</li>
 *   <li>{@code @AutoConfigureTestDatabase(replace = NONE)} — забороняє цю підміну: тест іде проти
 *       РЕАЛЬНОГО PostgreSQL з контейнера (інакше FTS — {@code tsvector}, {@code @@}, тригер — не працюватиме,
 *       а H2/HSQL їх не знають),</li>
 *   <li>{@code @Testcontainers + @Container + @ServiceConnection} — піднімає postgres:16-alpine у Docker
 *       і сам підставляє url/логін/пароль у DataSource (без ручного @DynamicPropertySource).</li>
 * </ul>
 * АВТОНОМНІСТЬ: {@code @DataJpaTest} запускає кожен тест у транзакції, яку ВІДКОЧУЄ в кінці. Тому
 * {@link #clearSeed()} спершу чистить стартові дані Liquibase (теж у цій транзакції — після тесту вони
 * повертаються), а кожен тест САМ готує свої записи й перевіряє лише їх; на id не покладається.
 */
@DataJpaTest(properties = "spring.jpa.show-sql=true")   // SQL у консоль — щоб побачити N+1 на власні очі
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)   // реальний Postgres
@Testcontainers
@Import(JpaGameRepositoryAdapter.class)   // адаптер потрібен для пошуку (2 запити) — у «зріз» він сам не потрапляє
class GameRepositoryDataJpaTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> db = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private GameJpaRepository repository;

    @Autowired
    private GameRepository gameRepository;   // той самий JPA-адаптер, але за нашим контрактом

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void clearSeed() {
        gameRepository.deleteAll();   // стартових 30 ігор не заважають; після тесту транзакція відкотиться
    }

    // ---------- допоміжні ----------

    private Developer developer(String name) {
        return em.persistAndFlush(new Developer(null, name));
    }

    private Game game(String title, String genre, String price, Developer developer) {
        return em.persistAndFlush(new Game(null, title, developer, 2020, genre, "PC",
                new BigDecimal(price), 8.0, "/cover.jpg"));
    }

    private Game game(String title, String genre, String price) {
        return game(title, genre, price, developer("Studio of " + title));
    }

    // ================= ПАГІНАЦІЯ І СОРТУВАННЯ =================

    @Test
    void page_returnsRequestedSize_withTotals() {
        for (int i = 1; i <= 25; i++) {
            game("Game " + i, "RPG", String.valueOf(i * 10));
        }

        Page<Game> page = repository.findAll(PageRequest.of(0, 10, Sort.by("id")));

        assertThat(page.getContent()).hasSize(10);
        assertThat(page.getTotalElements()).isEqualTo(25);
        assertThat(page.getTotalPages()).isEqualTo(3);
    }

    @Test
    void page_differentPages_returnDifferentRecords() {
        for (int i = 1; i <= 12; i++) {
            game("Game " + i, "RPG", "100.00");
        }

        List<String> first = repository.findAll(PageRequest.of(0, 5, Sort.by("id"))).map(Game::getTitle).toList();
        List<String> second = repository.findAll(PageRequest.of(1, 5, Sort.by("id"))).map(Game::getTitle).toList();

        assertThat(first).containsExactly("Game 1", "Game 2", "Game 3", "Game 4", "Game 5");
        assertThat(second).containsExactly("Game 6", "Game 7", "Game 8", "Game 9", "Game 10");
    }

    @Test
    void page_sortsByPriceDescending_inDatabase() {
        game("Cheap", "RPG", "100.00");
        game("Expensive", "RPG", "900.00");
        game("Middle", "RPG", "500.00");

        Page<Game> page = repository.findAll(PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "price")));

        assertThat(page.getContent()).extracting(Game::getTitle)
                .containsExactly("Expensive", "Middle", "Cheap");
    }

    // ================= ФІЛЬТР ЗА ПОЛЕМ =================

    @Test
    void filter_byGenreIgnoreCase_isAppliedBeforePaging() {
        game("Witcher 3", "RPG", "399.00");
        game("Elden Ring", "RPG", "1499.00");
        game("DOOM", "Shooter", "599.00");

        Page<Game> page = repository.findByGenreIgnoreCase("rpg", PageRequest.of(0, 1, Sort.by("id")));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getTotalElements()).isEqualTo(2);   // «Shooter» у підрахунок не потрапив
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    // ================= ПОВНОТЕКСТОВИЙ ПОШУК =================

    @Test
    void search_findsByWord_notBySubstring() {
        game("Hollow Knight", "Metroidvania", "259.00");
        game("Celeste", "Platformer", "299.00");

        assertThat(gameRepository.searchFullText("knight")).extracting(Game::getTitle)
                .containsExactly("Hollow Knight");
        assertThat(gameRepository.searchFullText("KNIGHT")).hasSize(1);   // регістр не важливий
        assertThat(gameRepository.searchFullText("kni")).isEmpty();       // підрядок — НЕ слово
    }

    @Test
    void search_multipleWords_narrowTheResult() {
        game("Dark Souls", "RPG", "499.00");
        game("Dark Wizard Tales", "Adventure", "199.00");

        assertThat(gameRepository.searchFullText("dark")).hasSize(2);
        assertThat(gameRepository.searchFullText("dark souls")).extracting(Game::getTitle)
                .containsExactly("Dark Souls");   // «І»: обидва слова мають бути в документі
    }

    @Test
    void search_looksIntoDeveloperAndGenre_notOnlyTitle() {
        game("Celeste", "Platformer", "299.00", developer("Maddy Makes Games"));

        assertThat(gameRepository.searchFullText("maddy")).extracting(Game::getTitle).containsExactly("Celeste");
        assertThat(gameRepository.searchFullText("platformer")).extracting(Game::getTitle).containsExactly("Celeste");
    }

    @Test
    void search_noMatch_returnsEmptyList() {
        game("Celeste", "Platformer", "299.00");

        assertThat(gameRepository.searchFullText("zzzunknown")).isEmpty();
    }

    @Test
    void search_triggerKeepsVectorInSyncOnUpdate() {
        // студія без слова «old», інакше воно лишиться у векторі (вага B) і після зміни назви
        Game saved = game("Old Name", "RPG", "100.00", developer("Acme Studio"));
        assertThat(gameRepository.searchFullText("old")).hasSize(1);

        saved.setTitle("Fresh Title");
        em.flush();   // UPDATE → тригер BEFORE UPDATE перераховує search_vector

        assertThat(gameRepository.searchFullText("fresh")).hasSize(1);
        assertThat(gameRepository.searchFullText("old")).isEmpty();
    }

    // ================= САМОСТІЙНА РОБОТА 2: РЕЛЕВАНТНІСТЬ =================

    @Test
    void search_ranksTitleMatchAboveMatchInOtherFields() {
        // Створюємо ПЕРШОЮ гру, де слово лише в назві студії (вага B). Вона має найменший id,
        // тож якби результати йшли просто за id — вона була б першою. А релевантність має поставити її останньою.
        game("Midnight Run", "Racing", "100.00", developer("Quasar Studio"));
        game("Quasar Hunter", "Action", "100.00", developer("Other Studio"));   // слово в НАЗВІ (вага A)
        game("Quasar", "Action", "100.00", developer("Another Studio"));        // слово в НАЗВІ (вага A)

        List<String> titles = gameRepository.searchFullText("quasar").stream().map(Game::getTitle).toList();

        assertThat(titles).hasSize(3);
        assertThat(titles.get(2)).isEqualTo("Midnight Run");   // збіг лише в студії — найменш релевантний
        assertThat(titles.subList(0, 2)).containsExactlyInAnyOrder("Quasar Hunter", "Quasar");
    }

    // ================= САМОСТІЙНА РОБОТА 1: N+1 =================

    @Test
    void nPlusOne_lazyAccess_runsOneQueryPerGame_whileEntityGraphNeedsOne() {
        int n = 5;
        for (int i = 1; i <= n; i++) {
            game("Game " + i, "RPG", "100.00");   // кожна гра — зі СВОЄЮ студією
        }
        Statistics stats = em.getEntityManager().getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);

        // --- ДО: звичайний запит без графа. Студії — LAZY-проксі, довантажуються по одній ---
        em.flush();
        em.clear();   // скидаємо кеш першого рівня, інакше студії вже «в пам'яті» і запитів не буде
        stats.clear();
        System.out.println("\n===== ДО (без @EntityGraph): 1 запит на ігри + по запиту на кожну студію =====");
        List<Game> lazy = em.getEntityManager()
                .createQuery("select g from Game g order by g.id", Game.class)
                .setMaxResults(10)
                .getResultList();
        lazy.forEach(g -> g.getDeveloper().getName());   // «маппер читає студію кожної гри»
        long withoutGraph = stats.getPrepareStatementCount();
        System.out.println("===== ДО: запитів до БД = " + withoutGraph + " =====\n");

        // --- ПІСЛЯ: findAll(Pageable) з @EntityGraph(attributePaths = "developer") ---
        em.clear();
        stats.clear();
        System.out.println("===== ПІСЛЯ (@EntityGraph): ігри і студії одним запитом з JOIN =====");
        Page<Game> graph = repository.findAll(PageRequest.of(0, 10, Sort.by("id")));
        graph.forEach(g -> g.getDeveloper().getName());
        long withGraph = stats.getPrepareStatementCount();
        System.out.println("===== ПІСЛЯ: запитів до БД = " + withGraph + " =====\n");

        assertThat(withoutGraph).as("1 запит на список + N на студії").isEqualTo(1 + n);
        assertThat(withGraph).as("JOIN: студії приїхали разом зі списком").isLessThanOrEqualTo(2);
        assertThat(withGraph).isLessThan(withoutGraph);
    }
}
