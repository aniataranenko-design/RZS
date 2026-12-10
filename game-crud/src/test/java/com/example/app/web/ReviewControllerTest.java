package com.example.app.web;

import com.example.app.exception.GameNotFoundException;
import com.example.app.exception.ReviewNotFoundException;
import com.example.app.service.ReviewService;
import com.example.app.web.dto.ReplyDto;
import com.example.app.web.dto.ReplyRequest;
import com.example.app.web.dto.ReviewDto;
import com.example.app.web.dto.ReviewRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Slice-тест web-шару відгуків: сервіс підмінено, Mongo і Postgres не потрібні. */
@WebMvcTest(ReviewController.class)
@SuppressWarnings("removal") // @MockBean позначено deprecated у Boot 3.4, але працює
class ReviewControllerTest {

    private static final String VALID = """
            { "author": "Anna", "text": "Чудова гра", "rating": 9, "playtimeHours": 40 }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReviewService service;

    private static ReviewDto dto(String id) {
        return new ReviewDto(id, 1L, "Anna", "Чудова гра", 9, 40,
                Instant.parse("2025-01-01T10:00:00Z"), List.of());
    }

    @Test
    void create_valid_returns201WithBody() throws Exception {
        when(service.create(eq(1L), any(ReviewRequest.class))).thenReturn(dto("abc"));

        mockMvc.perform(post("/api/games/1/reviews").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("abc"))
                .andExpect(jsonPath("$.gameId").value(1))
                .andExpect(jsonPath("$.rating").value(9));
    }

    @Test
    void create_missingGame_returns404() throws Exception {
        when(service.create(eq(999L), any(ReviewRequest.class))).thenThrow(new GameNotFoundException(999L));

        mockMvc.perform(post("/api/games/999/reviews").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Game with id 999 not found"));
    }

    @Test
    void create_emptyText_returns400WithDetails_andServiceNotCalled() throws Exception {
        String json = """
                { "author": "Anna", "text": "", "rating": 9 }
                """;

        mockMvc.perform(post("/api/games/1/reviews").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasItem("text: text не може бути порожнім")));

        verify(service, never()).create(any(), any());
    }

    @Test
    void create_ratingOutOfRange_returns400() throws Exception {
        String json = """
                { "author": "Anna", "text": "Ок", "rating": 11 }
                """;

        mockMvc.perform(post("/api/games/1/reviews").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasItem("rating: rating має бути від 1 до 10")));
    }

    @Test
    void create_nonNumericGameId_returns400() throws Exception {
        mockMvc.perform(post("/api/games/abc/reviews").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_returns200WithArray() throws Exception {
        when(service.findByGame(1L)).thenReturn(List.of(dto("2"), dto("1")));

        mockMvc.perform(get("/api/games/1/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value("2"));
    }

    @Test
    void list_missingGame_returns404() throws Exception {
        when(service.findByGame(5L)).thenThrow(new GameNotFoundException(5L));

        mockMvc.perform(get("/api/games/5/reviews")).andExpect(status().isNotFound());
    }

    @Test
    void delete_existing_returns204() throws Exception {
        mockMvc.perform(delete("/api/games/1/reviews/abc")).andExpect(status().isNoContent());

        verify(service).delete(1L, "abc");
    }

    @Test
    void delete_missingReview_returns404() throws Exception {
        doThrow(new ReviewNotFoundException("zzz")).when(service).delete(1L, "zzz");

        mockMvc.perform(delete("/api/games/1/reviews/zzz"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Review with id zzz not found"));
    }

    @Test
    void addReply_valid_returns201() throws Exception {
        ReviewDto withReply = new ReviewDto("abc", 1L, "Anna", "Текст", 9, null,
                Instant.parse("2025-01-01T10:00:00Z"),
                List.of(new ReplyDto("Bohdan", "Згоден", Instant.parse("2025-01-02T10:00:00Z"))));
        when(service.addReply(eq(1L), eq("abc"), any(ReplyRequest.class))).thenReturn(withReply);

        mockMvc.perform(post("/api/games/1/reviews/abc/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Bohdan\", \"text\": \"Згоден\" }"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.replies[0].author").value("Bohdan"));
    }

    @Test
    void addReply_emptyText_returns400() throws Exception {
        mockMvc.perform(post("/api/games/1/reviews/abc/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"author\": \"Bohdan\", \"text\": \"  \" }"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void searchByReplyAuthor_returnsList() throws Exception {
        when(service.findByReplyAuthor("Bohdan")).thenReturn(List.of(dto("abc")));

        mockMvc.perform(get("/api/reviews/search").param("replyAuthor", "Bohdan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void searchByReplyAuthor_missingParam_returns400() throws Exception {
        mockMvc.perform(get("/api/reviews/search")).andExpect(status().isBadRequest());
    }
}
