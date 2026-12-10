package com.example.app.service.mapper;

import com.example.app.domain.Game;
import com.example.app.web.dto.GameCardDto;
import com.example.app.web.dto.GameDetailDto;
import com.example.app.web.dto.GameRequest;
import org.springframework.stereotype.Component;

/** Перетворення domain <-> DTO. Мапінг винесено окремо від сервісу (SRP). */
@Component
public class GameMapper {

    public GameCardDto toCard(Game game) {
        return new GameCardDto(
                game.getId(),
                game.getTitle(),
                game.getGenre(),
                game.getPrice(),
                game.getCoverUrl()
        );
    }

    public GameDetailDto toDetail(Game game) {
        return new GameDetailDto(
                game.getId(),
                game.getTitle(),
                game.getDeveloper(),
                game.getReleaseYear(),
                game.getGenre(),
                game.getPlatform(),
                game.getPrice(),
                game.getRating(),
                game.getCoverUrl()
        );
    }

    /** id тут НЕ встановлюється — його задає репозиторій (create) або сервіс (update). */
    public Game toDomain(GameRequest request) {
        return new Game(
                null,
                request.title(),
                request.developer(),
                request.releaseYear(),
                request.genre(),
                request.platform(),
                request.price(),
                request.rating(),
                request.coverUrl()
        );
    }
}
