package com.example.app.web;

import com.example.app.AbstractIntegrationTest;
import com.example.app.repository.GameRepository;
import com.example.app.repository.mongo.ReviewRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * END-TO-END тест двох баз: РЕАЛЬНІ PostgreSQL (ігри) і MongoDB (відгуки) у Docker.
 * Нічого не мокаємо: контролер → сервіс → Postgres-перевірка гри → Mongo-запис.
 * Перед кожним тестом обидві бази очищаються.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewApiIntegrationTest extends AbstractIntegrationTest {

    private static final String REVIEW = """
            { "author": "%s", "text": "%s", "rating": %d, "playtimeHours": 12 }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private GameRepository games;

    @Autowired
    private ReviewRepository reviews;

    @BeforeEach
    void clean() {
        games.deleteAll();
        reviews.deleteAll();
    }

    private long givenGame() throws Exception {
        String body = mockMvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON).content("""
                        { "title": "Hades", "developer": "Supergiant", "releaseYear": 2020,
                          "genre": "Roguelike", "platform": "PC", "price": 349.00, "rating": 9.2 }
                        """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    /** Створює відгук через API і повертає його id (рядок ObjectId). */
    private String givenReview(long gameId, String author, String text, int rating) throws Exception {
        String body = mockMvc.perform(post("/api/games/" + gameId + "/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REVIEW.formatted(author, text, rating)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asText();
    }

    @Test
    void create_thenList_returnsReview() throws Exception {
        long gameId = givenGame();

        mockMvc.perform(post("/api/games/" + gameId + "/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REVIEW.formatted("Anna", "Чудова гра", 9)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.gameId").value(gameId))
                .andExpect(jsonPath("$.author").value("Anna"))
                .andExpect(jsonPath("$.replies.length()").value(0));

        mockMvc.perform(get("/api/games/" + gameId + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].text").value("Чудова гра"));
    }

    @Test
    void list_isSortedNewestFirst() throws Exception {
        long gameId = givenGame();
        givenReview(gameId, "A", "перший", 5);
        Thread.sleep(20);   // Mongo зберігає час з точністю до мс — розводимо записи в часі
        givenReview(gameId, "B", "другий", 6);
        Thread.sleep(20);
        givenReview(gameId, "C", "третій", 7);

        mockMvc.perform(get("/api/games/" + gameId + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].text").value("третій"))
                .andExpect(jsonPath("$[1].text").value("другий"))
                .andExpect(jsonPath("$[2].text").value("перший"));
    }

    @Test
    void list_showsOnlyReviewsOfThatGame() throws Exception {
        long first = givenGame();
        long second = givenGame();
        givenReview(first, "A", "для першої", 5);
        givenReview(second, "B", "для другої", 6);

        mockMvc.perform(get("/api/games/" + first + "/reviews"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].text").value("для першої"));
    }

    @Test
    void create_forMissingGame_returns404_andNothingIsSavedInMongo() throws Exception {
        mockMvc.perform(post("/api/games/999999/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REVIEW.formatted("Anna", "Текст", 5)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Game with id 999999 not found"));

        assertThat(reviews.count()).isZero();   // «FK» зроблено кодом: у Mongo нічого не потрапило
    }

    @Test
    void list_forMissingGame_returns404() throws Exception {
        mockMvc.perform(get("/api/games/999999/reviews")).andExpect(status().isNotFound());
    }

    @Test
    void create_emptyText_returns400() throws Exception {
        long gameId = givenGame();

        mockMvc.perform(post("/api/games/" + gameId + "/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(REVIEW.formatted("Anna", "", 5)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasItem("text: text не може бути порожнім")));

        assertThat(reviews.count()).isZero();
    }

    @Test
    void delete_removesReview_secondDeleteIs404() throws Exception {
        long gameId = givenGame();
        String reviewId = givenReview(gameId, "Anna", "Текст", 8);

        mockMvc.perform(delete("/api/games/" + gameId + "/reviews/" + reviewId))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/games/" + gameId + "/reviews"))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(delete("/api/games/" + gameId + "/reviews/" + reviewId))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_reviewThroughAnotherGameUrl_returns404_andReviewSurvives() throws Exception {
        long first = givenGame();
        long second = givenGame();
        String reviewId = givenReview(first, "Anna", "Текст", 8);

        mockMvc.perform(delete("/api/games/" + second + "/reviews/" + reviewId))
                .andExpect(status().isNotFound());

        assertThat(reviews.findById(reviewId)).isPresent();
    }

    @Test
    void deletingGame_removesItsReviewsFromMongo() throws Exception {
        long gameId = givenGame();
        givenReview(gameId, "A", "x", 5);
        givenReview(gameId, "B", "y", 6);
        assertThat(reviews.countByGameId(gameId)).isEqualTo(2);

        mockMvc.perform(delete("/api/games/" + gameId)).andExpect(status().isNoContent());

        assertThat(reviews.countByGameId(gameId)).isZero();   // каскад між БД через подію
    }

    @Test
    void reply_isStoredInsideReview_andFoundByNestedField() throws Exception {
        long gameId = givenGame();
        String reviewId = givenReview(gameId, "Anna", "Текст", 8);
        givenReview(gameId, "Ivan", "Без відповідей", 6);

        mockMvc.perform(post("/api/games/" + gameId + "/reviews/" + reviewId + "/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Bohdan\", \"text\": \"Згоден\" }"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.replies.length()").value(1))
                .andExpect(jsonPath("$.replies[0].author").value("Bohdan"));

        mockMvc.perform(get("/api/reviews/search").param("replyAuthor", "Bohdan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(reviewId));

        mockMvc.perform(get("/api/reviews/search").param("replyAuthor", "Nobody"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void reply_toUnknownReview_returns404() throws Exception {
        long gameId = givenGame();

        mockMvc.perform(post("/api/games/" + gameId + "/reviews/000000000000000000000000/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Bohdan\", \"text\": \"Привіт\" }"))
                .andExpect(status().isNotFound());
    }
}
