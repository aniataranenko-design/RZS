package com.example.app.service.mapper;

import com.example.app.domain.Developer;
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
                game.getDeveloper().getName(),   // читаємо LAZY-зв'язок: студія має бути вже завантажена (EntityGraph)
                game.getGenre(),
                game.getPrice(),
                game.getCoverUrl()
        );
    }

    public GameDetailDto toDetail(Game game) {
        return new GameDetailDto(
                game.getId(),
                game.getTitle(),
                game.getDeveloper().getName(),
                game.getReleaseYear(),
                game.getGenre(),
                game.getPlatform(),
                game.getPrice(),
                game.getRating(),
                game.getCoverUrl()
        );
    }

    /**
     * Студію створюємо «лише за назвою» (без id): знайти існуючу чи завести нову вирішує
     * шар збереження (адаптер), а не маппер.
     * <p>
     * id тут НЕ встановлюється — його задає репозиторій (create) або сервіс (update). */
    public Game toDomain(GameRequest request) {
        return new Game(
                null,
                request.title(),
                new Developer(null, request.developer()),
                request.releaseYear(),
                request.genre(),
                request.platform(),
                request.price(),
                request.rating(),
                request.coverUrl()
        );
    }
}
