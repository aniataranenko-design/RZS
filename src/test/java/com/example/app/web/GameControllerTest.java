package com.example.app.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Інтеграційні тести всіх 5 ендпоінтів + фільтра + валідації. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class GameControllerTest {

    private static final String VALID_BODY = """
            { "title": "Hades", "developer": "Supergiant Games", "releaseYear": 2020,
              "genre": "Roguelike", "platform": "PC", "price": 349.00, "rating": 9.2 }
            """;

    @Autowired
    private MockMvc mvc;

    @Test
    void listReturnsSeededGamesAsCards() throws Exception {
        mvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].developer").doesNotExist()); // картка — не повний об'єкт
    }

    @Test
    void filterByGenre() throws Exception {
        mvc.perform(get("/api/games").param("genre", "rpg"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void getOneReturnsDetail() throws Exception {
        mvc.perform(get("/api/games/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("The Witcher 3: Wild Hunt"))
                .andExpect(jsonPath("$.developer").value("CD Projekt Red"));
    }

    @Test
    void getMissingReturns404() throws Exception {
        mvc.perform(get("/api/games/999")).andExpect(status().isNotFound());
    }

    @Test
    void createReturns201WithServerId() throws Exception {
        mvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.title").value("Hades"));
    }

    @Test
    void createInvalidReturns400() throws Exception {
        mvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"title\": \"\", \"developer\": \"X\", \"releaseYear\": -5, \"genre\": \"RPG\" }"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateExisting() throws Exception {
        mvc.perform(put("/api/games/1").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Hades"));
    }

    @Test
    void updateMissingReturns404() throws Exception {
        mvc.perform(put("/api/games/999").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteThenGetReturns404() throws Exception {
        mvc.perform(delete("/api/games/2")).andExpect(status().isNoContent());
        mvc.perform(get("/api/games/2")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/games/2")).andExpect(status().isNotFound());
    }
}
