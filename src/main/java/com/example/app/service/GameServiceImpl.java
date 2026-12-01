package com.example.app.service;

import com.example.app.domain.Game;
import com.example.app.exception.GameNotFoundException;
import com.example.app.repository.GameRepository;
import com.example.app.service.mapper.GameMapper;
import com.example.app.web.dto.GameCardDto;
import com.example.app.web.dto.GameDetailDto;
import com.example.app.web.dto.GameRequest;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class GameServiceImpl implements GameService {

    private final GameRepository repository;
    private final GameMapper mapper;

    public GameServiceImpl(GameRepository repository, GameMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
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
    }
}
