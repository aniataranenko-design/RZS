package com.example.app.web;

import com.example.app.AbstractIntegrationTest;
import com.example.app.repository.GameRepository;
import com.example.app.repository.jpa.DeveloperJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * END-TO-END тест: піднімає весь застосунок (@SpringBootTest) з РЕАЛЬНИМИ бінами —
 * контролер, сервіс, маппер, JPA-репозиторій, GlobalExceptionHandler — і РЕАЛЬНИМ PostgreSQL
 * у Docker (Testcontainers, див. {@link AbstractIntegrationTest}). Нічого не мокаємо.
 *
 * Перед кожним тестом сховище очищається (deleteAll), тож кожен тест сам створює
 * рівно ті дані, які йому потрібні (через {@link #givenGame}), і не залежить від сідера
 * та від інших тестів.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GameApiIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private GameRepository repository;

    @Autowired
    private DeveloperJpaRepository developers;

    @BeforeEach
    void clearState() {
        repository.deleteAll();
    }

    /** Створює гру через API і повертає реальний id, який призначив сервер. */
    private long givenGame(String title, String genre) throws Exception {
        return givenGame(title, genre, "100.00");
    }

    private long givenGame(String title, String genre, String price) throws Exception {
        String json = """
                { "title": "%s", "developer": "Studio", "releaseYear": 2020,
                  "genre": "%s", "platform": "PC", "price": %s, "rating": 8.0 }
                """.formatted(title, genre, price);

        String body = mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    @Test
    void getAll_whenEmpty_returnsEmptyList() throws Exception {
        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getAll_returnsExactlyWhatTestCreated_andFiltersByGenre() throws Exception {
        givenGame("Witcher 3", "RPG");
        givenGame("Elden Ring", "RPG");
        givenGame("Civilization VI", "Strategy");

        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(get("/api/games").param("genre", "rpg"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void fullCycle_createReadUpdateDelete() throws Exception {
        long id = givenGame("Hades", "Roguelike");

        // READ
        mockMvc.perform(get("/api/games/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Hades"))
                .andExpect(jsonPath("$.developer").value("Studio"));

        // UPDATE
        mockMvc.perform(put("/api/games/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Hades II", "developer": "Supergiant Games",
                                  "releaseYear": 2025, "genre": "Roguelike" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) id))
                .andExpect(jsonPath("$.title").value("Hades II"));

        // DELETE → 204, потім 404 (справді видалено)
        mockMvc.perform(delete("/api/games/" + id))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/games/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getById_missing_returns404ThroughRealHandler() throws Exception {
        mockMvc.perform(get("/api/games/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    void create_invalid_returns400ThroughRealValidation() throws Exception {
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "", "developer": "", "releaseYear": -1, "genre": "", "rating": 15 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.details.length()").value(5));
    }

    // ---------------- Модуль 2: пагінація і сортування ----------------

    @Test
    void page_25games_size10_returnsTenItemsAndTotals() throws Exception {
        for (int i = 1; i <= 25; i++) {
            givenGame("Game " + i, "RPG");
        }

        mockMvc.perform(get("/api/games/page").param("page", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(10))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].title").value("Game 1"));

        // остання сторінка — лише 5 записів, що лишилися
        mockMvc.perform(get("/api/games/page").param("page", "2").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(5))
                .andExpect(jsonPath("$.content[0].title").value("Game 21"));
    }

    @Test
    void page_sortByPriceDesc_ordersInDatabase() throws Exception {
        givenGame("Cheap", "RPG", "100.00");
        givenGame("Expensive", "RPG", "900.00");
        givenGame("Middle", "RPG", "500.00");

        mockMvc.perform(get("/api/games/page").param("sort", "price,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Expensive"))
                .andExpect(jsonPath("$.content[1].title").value("Middle"))
                .andExpect(jsonPath("$.content[2].title").value("Cheap"));
    }

    @Test
    void page_filterByGenre_worksTogetherWithPaging() throws Exception {
        givenGame("Witcher 3", "RPG");
        givenGame("Elden Ring", "RPG");
        givenGame("Baldur's Gate 3", "RPG");
        givenGame("DOOM", "Shooter");

        mockMvc.perform(get("/api/games/page")
                        .param("genre", "rpg").param("size", "2").param("sort", "title,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Baldur's Gate 3"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    // ---------------- Модуль 2 (оглядово): VIEW і функція ----------------

    @Test
    void onSale_readsViewWithGamesCheaperThan500() throws Exception {
        givenGame("Celeste", "Platformer", "299.00");
        givenGame("Elden Ring", "RPG", "1499.00");

        mockMvc.perform(get("/api/games/on-sale"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Celeste"));
    }

    @Test
    void count_callsStoredFunction() throws Exception {
        givenGame("A", "RPG");
        givenGame("B", "RPG");
        givenGame("C", "Shooter");

        mockMvc.perform(get("/api/games/count").param("genre", "RPG"))
                .andExpect(status().isOk())
                .andExpect(content().string("2"));
    }

    // ---------------- ПЗ 2.5: зв'язок Game → Developer, пошук ----------------

    @Test
    void games_withSameDeveloperName_shareOneDeveloperRow() throws Exception {
        givenGame("A", "RPG");   // givenGame завжди ставить developer = "Studio"
        givenGame("B", "RPG");

        // find-or-create: друга гра перевикористала студію, а не створила дубль
        org.assertj.core.api.Assertions.assertThat(developers.count()).isEqualTo(1);
    }

    @Test
    void page_cardsContainDeveloperName() throws Exception {
        givenGame("Hades", "Roguelike");

        mockMvc.perform(get("/api/games/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].developer").value("Studio"));
    }

    @Test
    void search_findsByWord_ranksAndNarrowsByMultipleWords() throws Exception {
        givenGame("Dark Souls", "RPG");
        givenGame("Dark Wizard Tales", "Adventure");
        givenGame("Celeste", "Platformer");

        // слово «dark» є у двох назвах
        mockMvc.perform(get("/api/games/search").param("q", "dark"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // два слова — логічне «І»: лишається одна гра
        mockMvc.perform(get("/api/games/search").param("q", "dark souls"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Dark Souls"))
                .andExpect(jsonPath("$[0].developer").value("Studio"));

        // підрядок — не слово: нічого не знаходить
        mockMvc.perform(get("/api/games/search").param("q", "dar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void search_blankQuery_returnsEmptyList() throws Exception {
        givenGame("Dark Souls", "RPG");

        mockMvc.perform(get("/api/games/search").param("q", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void search_seesGameAfterUpdate_triggerKeepsVectorInSync() throws Exception {
        long id = givenGame("Old Name", "RPG");

        mockMvc.perform(put("/api/games/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Brand New Title", "developer": "Studio",
                                  "releaseYear": 2020, "genre": "RPG" }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/games/search").param("q", "brand"))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/games/search").param("q", "old"))
                .andExpect(jsonPath("$.length()").value(0));
    }
}
