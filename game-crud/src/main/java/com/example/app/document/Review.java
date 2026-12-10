package com.example.app.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Відгук гравця на гру — ДОКУМЕНТ у колекції {@code reviews} (MongoDB).
 * <p>
 * Чому саме тут MongoDB, а не Postgres: відгуки — це потік коротких, слабко структурованих записів,
 * які завжди читаються цілим документом разом із відповідями; у них немає JOIN-ів і складних
 * транзакцій, а набір полів може змінюватися (час гри, теги, скріншоти) без міграцій.
 * <p>
 * {@code gameId} — ЗВИЧАЙНЕ поле з id гри з PostgreSQL, а не зовнішній ключ: між двома різними БД
 * FK не існує. Цілісність («гра має існувати») забезпечує код сервісу.
 * <p>
 * Складений індекс {@code gameId + createdAt(-1)} точно відповідає запиту
 * «відгуки гри, найновіші першими». Створюється при старті завдяки
 * {@code spring.data.mongodb.auto-index-creation=true}.
 */
@Document(collection = "reviews")
@CompoundIndex(name = "game_created_idx", def = "{'gameId': 1, 'createdAt': -1}")
public class Review {

    /** У Mongo — ObjectId, у Java — рядок: генерує сама база при першому save. */
    @Id
    private String id;

    /** id гри в PostgreSQL (logical reference, не FK). */
    private Long gameId;

    private String author;
    private String text;

    /** Оцінка 1–10. */
    private int rating;

    /** Скільки годин гравець провів у грі (необов'язково). */
    private Integer playtimeHours;

    private Instant createdAt;

    /** Вкладені документи: відповіді на відгук. */
    private List<Reply> replies = new ArrayList<>();

    public Review() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Long getGameId() {
        return gameId;
    }

    public void setGameId(Long gameId) {
        this.gameId = gameId;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public int getRating() {
        return rating;
    }

    public void setRating(int rating) {
        this.rating = rating;
    }

    public Integer getPlaytimeHours() {
        return playtimeHours;
    }

    public void setPlaytimeHours(Integer playtimeHours) {
        this.playtimeHours = playtimeHours;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public List<Reply> getReplies() {
        return replies;
    }

    public void setReplies(List<Reply> replies) {
        this.replies = replies;
    }
}
