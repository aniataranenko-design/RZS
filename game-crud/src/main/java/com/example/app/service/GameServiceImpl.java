package com.example.app.service;

import com.example.app.domain.Game;
import com.example.app.event.GameDeletedEvent;
import com.example.app.exception.GameNotFoundException;
import com.example.app.repository.GameRepository;
import com.example.app.service.mapper.GameMapper;
import com.example.app.web.dto.GameCardDto;
import com.example.app.web.dto.GameDetailDto;
import com.example.app.web.dto.GameRequest;
import com.example.app.web.dto.PageDto;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class GameServiceImpl implements GameService {

    private final GameRepository repository;
    private final GameMapper mapper;
    private final ApplicationEventPublisher events;

    public GameServiceImpl(GameRepository repository, GameMapper mapper, ApplicationEventPublisher events) {
        this.repository = repository;
        this.mapper = mapper;
        this.events = events;
    }

    @Override
    public List<GameCardDto> findAll(String genre) {
        boolean noFilter = genre == null || genre.isBlank();
        return repository.findAll().stream()
                .filter(g -> noFilter || genre.trim().equalsIgnoreCase(g.getGenre()))
                .map(mapper::toCard)
                .toList();
    }

    @Override
    public GameDetailDto findById(Long id) {
        return repository.findById(id)
                .map(mapper::toDetail)
                .orElseThrow(() -> new GameNotFoundException(id));
    }

    @Override
    public GameDetailDto create(GameRequest request) {
        Game saved = repository.save(mapper.toDomain(request));
        return mapper.toDetail(saved);
    }

    @Override
    public GameDetailDto update(Long id, GameRequest request) {
        if (repository.findById(id).isEmpty()) {
            throw new GameNotFoundException(id);
        }
        Game game = mapper.toDomain(request);
        game.setId(id);
        return mapper.toDetail(repository.save(game));
    }

    @Override
    public void delete(Long id) {
        if (!repository.deleteById(id)) {
            throw new GameNotFoundException(id);
        }
        // ПЗ 2.6: гру прибрано з PostgreSQL → повідомляємо, щоб відгуки в MongoDB теж видалились (FK між БД немає)
        events.publishEvent(new GameDeletedEvent(id));
    }

    // ---------------- Модуль 2 ----------------

    @Override
    public PageDto<GameCardDto> findPage(String genre, Pageable pageable) {
        String filter = (genre == null || genre.isBlank()) ? null : genre.trim();
        Page<Game> page = repository.findPage(filter, pageable);
        // Spring-тип Page мапимо у власний вузький PageDto: вміст карток + метадані сторінки
        List<GameCardDto> content = page.getContent().stream().map(mapper::toCard).toList();
        return new PageDto<>(content, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    public List<GameCardDto> search(String q) {
        if (q == null || q.isBlank()) {
            return List.of();
        }
        return repository.searchFullText(q.trim()).stream().map(mapper::toCard).toList();
    }

    @Override
    public List<GameCardDto> findOnSale() {
        return repository.findOnSale().stream()
                .map(r -> new GameCardDto(r.id(), r.title(), r.developer(), r.genre(), r.price(), r.coverUrl()))
                .toList();
    }

    @Override
    public long countByGenre(String genre) {
        return repository.countByGenreFunction(genre);
    }
}
