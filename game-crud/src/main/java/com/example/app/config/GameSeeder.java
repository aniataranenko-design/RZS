package com.example.app.config;

import com.example.app.domain.Developer;
import com.example.app.domain.Game;
import com.example.app.repository.GameRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Наповнює in-memory сховище стартовими іграми під час запуску (Модуль 1).
 * Модуль 2: у PostgreSQL стартові дані вставляє Liquibase (002-seed-games.yaml),
 * тому сидер активний лише з профілем {@code inmemory} — інакше кожен перезапуск
 * дописував би в БД ті самі 5 ігор ще раз.
 */
@Component
@Profile("inmemory")
public class GameSeeder implements ApplicationRunner {

    private final GameRepository repository;

    public GameSeeder(GameRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed();
    }

    /** Наповнити сховище стартовими іграми. */
    public void seed() {
        repository.save(new Game(null, "The Witcher 3: Wild Hunt", new Developer(null, "CD Projekt Red"), 2015,
                "RPG", "PC", new BigDecimal("399.00"), 9.7,
                "https://example.com/covers/witcher3.jpg"));
        repository.save(new Game(null, "S.T.A.L.K.E.R. 2: Heart of Chornobyl", new Developer(null, "GSC Game World"), 2024,
                "Shooter", "PC", new BigDecimal("1299.00"), 8.4,
                "https://example.com/covers/stalker2.jpg"));
        repository.save(new Game(null, "Hollow Knight", new Developer(null, "Team Cherry"), 2017,
                "Metroidvania", "Nintendo Switch", new BigDecimal("259.00"), 9.3,
                "https://example.com/covers/hollow-knight.jpg"));
        repository.save(new Game(null, "Civilization VI", new Developer(null, "Firaxis Games"), 2016,
                "Strategy", "PC", new BigDecimal("599.00"), 8.8,
                "https://example.com/covers/civ6.jpg"));
        repository.save(new Game(null, "Elden Ring", new Developer(null, "FromSoftware"), 2022,
                "RPG", "PlayStation 5", new BigDecimal("1499.00"), 9.6,
                "https://example.com/covers/elden-ring.jpg"));
    }
}
