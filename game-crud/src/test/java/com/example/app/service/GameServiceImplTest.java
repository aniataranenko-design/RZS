package com.example.app.service;

import com.example.app.domain.Developer;
import com.example.app.domain.Game;
import com.example.app.event.GameDeletedEvent;
import com.example.app.exception.GameNotFoundException;
import com.example.app.repository.GameRepository;
import com.example.app.service.mapper.GameMapper;
import com.example.app.web.dto.GameCardDto;
import com.example.app.web.dto.GameDetailDto;
import com.example.app.web.dto.GameRequest;
import com.example.app.web.dto.PageDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * МОДУЛЬНИЙ тест сервісу: без Spring, усі залежності (репозиторій і маппер) — mock.
 * Перевіряємо лише логіку GameServiceImpl в ізоляції.
 */
class GameServiceImplTest {

    private GameRepository repository;
    private GameMapper mapper;
    private ApplicationEventPublisher events;
    private GameServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(GameRepository.class);
        mapper = mock(GameMapper.class);
        events = mock(ApplicationEventPublisher.class);
        service = new GameServiceImpl(repository, mapper, events);
    }

    // ---------- тестові дані ----------

    private static Game game(Long id, String title, String genre) {
        return new Game(id, title, new Developer(null, "Studio"), 2020, genre, "PC",
                new BigDecimal("100.00"), 8.0, "/cover.jpg");
    }

    private static GameDetailDto detail(Long id, String title) {
        return new GameDetailDto(id, title, "Studio", 2020, "RPG", "PC",
                new BigDecimal("100.00"), 8.0, "/cover.jpg");
    }

    private static GameRequest request(String title) {
        return new GameRequest(title, "Studio", 2020, "RPG", "PC",
                new BigDecimal("100.00"), 8.0, "/cover.jpg");
    }

    // ---------- findAll ----------

    @Test
    void findAll_withoutFilter_mapsEveryGameToCard() {
        Game a = game(1L, "A", "RPG");
        Game b = game(2L, "B", "Shooter");
        when(repository.findAll()).thenReturn(List.of(a, b));
        when(mapper.toCard(a)).thenReturn(new GameCardDto(1L, "A", "Studio", "RPG", null, null));
        when(mapper.toCard(b)).thenReturn(new GameCardDto(2L, "B", "Studio", "Shooter", null, null));

        List<GameCardDto> result = service.findAll(null);

        assertThat(result).extracting(GameCardDto::title).containsExactly("A", "B");
    }

    @Test
    void findAll_withGenre_filtersIgnoringCase() {
        Game rpg = game(1L, "A", "RPG");
        Game shooter = game(2L, "B", "Shooter");
        when(repository.findAll()).thenReturn(List.of(rpg, shooter));
        when(mapper.toCard(rpg)).thenReturn(new GameCardDto(1L, "A", "Studio", "RPG", null, null));

        List<GameCardDto> result = service.findAll("rpg");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo(1L);
        verify(mapper, never()).toCard(shooter);
    }

    // ---------- findById ----------

    @Test
    void findById_existing_returnsDetailDto() {
        Game witcher = game(1L, "Witcher", "RPG");
        GameDetailDto dto = detail(1L, "Witcher");
        when(repository.findById(1L)).thenReturn(Optional.of(witcher));
        when(mapper.toDetail(witcher)).thenReturn(dto);

        GameDetailDto result = service.findById(1L);

        assertThat(result).isEqualTo(dto);
        verify(repository).findById(1L);
        verify(mapper).toDetail(witcher);
    }

    @Test
    void findById_missing_throwsNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(999L))
                .isInstanceOf(GameNotFoundException.class)
                .hasMessageContaining("999");
    }

    // ---------- create ----------

    @Test
    void create_savesWithoutIdAndReturnsAssignedId() {
        GameRequest req = request("Hades");
        Game toSave = game(null, "Hades", "RPG");
        when(mapper.toDomain(req)).thenReturn(toSave);
        // репозиторій "призначає" id, як це робить InMemoryGameRepository
        when(repository.save(toSave)).thenAnswer(inv -> {
            Game g = inv.getArgument(0);
            g.setId(6L);
            return g;
        });
        when(mapper.toDetail(toSave)).thenAnswer(inv -> detail(((Game) inv.getArgument(0)).getId(), "Hades"));

        GameDetailDto result = service.create(req);

        assertThat(result.id()).isEqualTo(6L);
        assertThat(result.title()).isEqualTo("Hades");
        verify(repository).save(toSave);
    }

    // ---------- update ----------

    @Test
    void update_existing_savesWithPathId() {
        GameRequest req = request("Witcher 3 GOTY");
        Game fromRequest = game(null, "Witcher 3 GOTY", "RPG");
        when(repository.findById(1L)).thenReturn(Optional.of(game(1L, "Witcher 3", "RPG")));
        when(mapper.toDomain(req)).thenReturn(fromRequest);
        when(repository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mapper.toDetail(any(Game.class))).thenReturn(detail(1L, "Witcher 3 GOTY"));

        GameDetailDto result = service.update(1L, req);

        ArgumentCaptor<Game> saved = ArgumentCaptor.forClass(Game.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(1L);
        assertThat(result.title()).isEqualTo("Witcher 3 GOTY");
    }

    @Test
    void update_missing_throwsNotFoundAndDoesNotSave() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(999L, request("X")))
                .isInstanceOf(GameNotFoundException.class);
        verify(repository, never()).save(any());
    }

    // ---------- delete ----------

    @Test
    void delete_existing_callsRepository() {
        when(repository.deleteById(1L)).thenReturn(true);

        service.delete(1L);

        verify(repository).deleteById(1L);
    }

    @Test
    void delete_existing_publishesGameDeletedEvent() {
        when(repository.deleteById(1L)).thenReturn(true);

        service.delete(1L);

        // ПЗ 2.6: подія, за якою відгуки в MongoDB будуть видалені
        verify(events).publishEvent(new GameDeletedEvent(1L));
    }

    @Test
    void delete_missing_doesNotPublishEvent() {
        when(repository.deleteById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(999L)).isInstanceOf(GameNotFoundException.class);

        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void delete_missing_throwsNotFound() {
        when(repository.deleteById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(999L))
                .isInstanceOf(GameNotFoundException.class)
                .hasMessageContaining("999");
    }

    // ---------- Модуль 2: findPage ----------

    @Test
    void findPage_mapsSpringPageToPageDto() {
        Game witcher = game(3L, "Witcher", "RPG");
        Pageable pageable = PageRequest.of(1, 2);
        // друга сторінка по 2 з 5 записів загалом
        when(repository.findPage(isNull(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(witcher), pageable, 5));
        when(mapper.toCard(witcher)).thenReturn(new GameCardDto(3L, "Witcher", "Studio", "RPG", null, null));

        PageDto<GameCardDto> result = service.findPage("  ", pageable); // порожній жанр = без фільтра

        assertThat(result.content()).extracting(GameCardDto::title).containsExactly("Witcher");
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.totalElements()).isEqualTo(5);
        assertThat(result.totalPages()).isEqualTo(3);
    }

    @Test
    void findPage_passesTrimmedGenreToRepository() {
        Pageable pageable = PageRequest.of(0, 10);
        when(repository.findPage(eq("RPG"), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.findPage(" RPG ", pageable);

        verify(repository).findPage("RPG", pageable);
    }

    // ---------- ПЗ 2.5: search ----------

    @Test
    void search_delegatesTrimmedQueryToRepository_andMapsToCards() {
        Game witcher = game(3L, "Witcher", "RPG");
        when(repository.searchFullText("witcher 3")).thenReturn(List.of(witcher));
        when(mapper.toCard(witcher)).thenReturn(new GameCardDto(3L, "Witcher", "Studio", "RPG", null, null));

        List<GameCardDto> result = service.search("  witcher 3 ");

        assertThat(result).extracting(GameCardDto::title).containsExactly("Witcher");
        verify(repository).searchFullText("witcher 3");
    }

    @Test
    void search_blankQuery_returnsEmptyWithoutTouchingRepository() {
        assertThat(service.search("   ")).isEmpty();
        assertThat(service.search(null)).isEmpty();

        verify(repository, never()).searchFullText(any());
    }
}
