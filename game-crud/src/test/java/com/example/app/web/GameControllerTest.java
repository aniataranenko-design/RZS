package com.example.app.web;

import com.example.app.exception.GameNotFoundException;
import com.example.app.service.GameService;
import com.example.app.web.dto.GameCardDto;
import com.example.app.web.dto.GameDetailDto;
import com.example.app.web.dto.GameRequest;
import com.example.app.web.dto.PageDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ІНТЕГРАЦІЙНИЙ (slice) тест web-шару: @WebMvcTest піднімає лише контролер,
 * Jackson, валідацію та GlobalExceptionHandler. Сервіс підмінено @MockBean.
 */
@WebMvcTest(GameController.class)
@SuppressWarnings("removal") // @MockBean позначено deprecated у Boot 3.4 (заміна — @MockitoBean), але він працює
class GameControllerTest {

    private static final String VALID_JSON = """
            { "title": "Hades", "developer": "Supergiant Games", "releaseYear": 2020,
              "genre": "Roguelike", "platform": "PC", "price": 349.00, "rating": 9.2 }
            """;

    /** Порожня назва + від'ємний рік → рівно 2 помилки валідації. */
    private static final String INVALID_JSON = """
            { "title": "", "developer": "Test", "releaseYear": -5, "genre": "RPG" }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GameService service;

    private static GameDetailDto detail(Long id, String title) {
        return new GameDetailDto(id, title, "Supergiant Games", 2020, "Roguelike", "PC",
                new BigDecimal("349.00"), 9.2, "/cover.jpg");
    }

    // ---------- GET список ----------

    @Test
    void getAll_returns200WithCards() throws Exception {
        when(service.findAll(null)).thenReturn(List.of(
                new GameCardDto(1L, "Witcher 3", "Studio", "RPG", new BigDecimal("399.00"), "/w.jpg"),
                new GameCardDto(2L, "Hollow Knight", "Studio", "Metroidvania", new BigDecimal("259.00"), "/h.jpg")));

        mockMvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Witcher 3"))
                .andExpect(jsonPath("$[1].genre").value("Metroidvania"));
    }

    @Test
    void getAll_withGenre_passesFilterToService() throws Exception {
        when(service.findAll("RPG")).thenReturn(List.of(
                new GameCardDto(1L, "Witcher 3", "Studio", "RPG", null, null)));

        mockMvc.perform(get("/api/games").param("genre", "RPG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        verify(service).findAll("RPG");
    }

    // ---------- GET /{id} ----------

    @Test
    void getById_returns200WithDetails() throws Exception {
        when(service.findById(1L)).thenReturn(detail(1L, "Hades"));

        mockMvc.perform(get("/api/games/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Hades"))
                .andExpect(jsonPath("$.developer").value("Supergiant Games"))
                .andExpect(jsonPath("$.rating").value(9.2));
    }

    @Test
    void getById_missing_returns404WithErrorBody() throws Exception {
        when(service.findById(999L)).thenThrow(new GameNotFoundException(999L));

        mockMvc.perform(get("/api/games/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Game with id 999 not found"))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test
    void getById_notANumber_returns400WithErrorBody() throws Exception {
        mockMvc.perform(get("/api/games/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid value 'abc' for parameter 'id'"));
    }

    // ---------- POST ----------

    @Test
    void create_valid_returns201() throws Exception {
        when(service.create(any(GameRequest.class))).thenReturn(detail(6L, "Hades"));

        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.title").value("Hades"));
    }

    @Test
    void create_invalid_returns400WithDetails() throws Exception {
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.details").isArray())
                .andExpect(jsonPath("$.details.length()").value(2))
                .andExpect(jsonPath("$.details", hasItem("title: title не може бути порожнім")));

        verify(service, never()).create(any());
    }

    @Test
    void create_malformedJson_returns400() throws Exception {
        mockMvc.perform(post("/api/games")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not a json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Malformed JSON request"));
    }

    // ---------- PUT ----------

    @Test
    void update_existing_returns200() throws Exception {
        when(service.update(eq(1L), any(GameRequest.class))).thenReturn(detail(1L, "Hades"));

        mockMvc.perform(put("/api/games/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Hades"));
    }

    @Test
    void update_missing_returns404() throws Exception {
        when(service.update(eq(999L), any(GameRequest.class))).thenThrow(new GameNotFoundException(999L));

        mockMvc.perform(put("/api/games/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void update_invalid_returns400() throws Exception {
        mockMvc.perform(put("/api/games/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details").isArray());

        verify(service, never()).update(any(), any());
    }

    // ---------- DELETE ----------

    @Test
    void delete_existing_returns204() throws Exception {
        mockMvc.perform(delete("/api/games/1"))
                .andExpect(status().isNoContent());

        verify(service).delete(1L);
    }

    @Test
    void delete_missing_returns404() throws Exception {
        doThrow(new GameNotFoundException(999L)).when(service).delete(999L);

        mockMvc.perform(delete("/api/games/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Game with id 999 not found"));
    }

    // ---------- Модуль 2: GET /page ----------

    @Test
    void page_returnsPageDtoWithContentAndMetadata() throws Exception {
        PageDto<GameCardDto> page = new PageDto<>(
                List.of(new GameCardDto(1L, "Witcher 3", "Studio", "RPG", new BigDecimal("399.00"), "/w.jpg")),
                0, 10, 30, 3);
        when(service.findPage(isNull(), any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/games/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Witcher 3"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(30))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void page_queryParamsAreConvertedToPageable() throws Exception {
        when(service.findPage(eq("RPG"), any(Pageable.class)))
                .thenReturn(new PageDto<>(List.of(), 1, 5, 0, 0));

        mockMvc.perform(get("/api/games/page")
                        .param("genre", "RPG")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sort", "price,desc"))
                .andExpect(status().isOk());

        // перевіряємо, що Spring зібрав Pageable саме з ?page=&size=&sort=
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(service).findPage(eq("RPG"), captor.capture());
        Pageable pageable = captor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(1);
        assertThat(pageable.getPageSize()).isEqualTo(5);
        assertThat(pageable.getSort().getOrderFor("price"))
                .isNotNull()
                .extracting(Sort.Order::getDirection)
                .isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void page_withoutParams_usesDefaults_page0_size10_sortById() throws Exception {
        when(service.findPage(isNull(), any(Pageable.class)))
                .thenReturn(new PageDto<>(List.of(), 0, 10, 0, 0));

        mockMvc.perform(get("/api/games/page")).andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(service).findPage(isNull(), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
        assertThat(captor.getValue().getPageSize()).isEqualTo(10);
        assertThat(captor.getValue().getSort().getOrderFor("id")).isNotNull();
    }

    @Test
    void count_withoutGenre_returns400WithErrorBody() throws Exception {
        mockMvc.perform(get("/api/games/count"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Required parameter 'genre' is missing"));
    }

    // ---------- ПЗ 2.5: GET /search ----------

    @Test
    void search_returnsCardsFromService_andIsNotShadowedByIdMapping() throws Exception {
        when(service.search("dark souls")).thenReturn(List.of(
                new GameCardDto(7L, "Dark Souls", "FromSoftware", "RPG", new BigDecimal("499.00"), "/d.jpg")));

        // /search має іти перед /{id}: інакше "search" спробували б розібрати як Long id → 400
        mockMvc.perform(get("/api/games/search").param("q", "dark souls"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Dark Souls"))
                .andExpect(jsonPath("$[0].developer").value("FromSoftware"));
    }

    @Test
    void search_withoutQ_returns400() throws Exception {
        mockMvc.perform(get("/api/games/search"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
