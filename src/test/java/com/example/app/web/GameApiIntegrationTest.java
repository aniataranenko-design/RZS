package com.example.app.web;

import com.example.app.repository.GameRepository;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * END-TO-END тест: піднімає весь застосунок (@SpringBootTest) з РЕАЛЬНИМИ бінами —
 * контролер, сервіс, маппер, репозиторій, GlobalExceptionHandler. Нічого не мокаємо.
 *
 * Перед кожним тестом сховище очищається (deleteAll), тож кожен тест сам створює
 * рівно ті дані, які йому потрібні (через {@link #givenGame}), і не залежить від сідера
 * та від інших тестів.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GameApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private GameRepository repository;

    @BeforeEach
    void clearState() {
        repository.deleteAll();
    }

    /** Створює гру через API і повертає реальний id, який призначив сервер. */
    private long givenGame(String title, String genre) throws Exception {
        String json = """
                { "title": "%s", "developer": "Studio", "releaseYear": 2020,
                  "genre": "%s", "platform": "PC", "price": 100.00, "rating": 8.0 }
                """.formatted(title, genre);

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
}
