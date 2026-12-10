package com.example.app.service;

import com.example.app.event.GameDeletedEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Каскадне видалення між БД: коли гру видалено з PostgreSQL, прибираємо її відгуки з MongoDB.
 * Транзакції, що охоплює обидві бази, немає — це «eventual consistency» вручну: спершу Postgres,
 * потім Mongo. Якщо Mongo впаде між кроками, лишаться «осиротілі» відгуки (вони недосяжні через API,
 * бо гру вже не знайдено); у промислових системах це добирає фонове завдання або outbox.
 */
@Component
@Profile("!inmemory")
public class ReviewCleanupListener {

    private final ReviewService reviews;

    public ReviewCleanupListener(ReviewService reviews) {
        this.reviews = reviews;
    }

    @EventListener
    public void onGameDeleted(GameDeletedEvent event) {
        reviews.deleteAllByGame(event.gameId());
    }
}
