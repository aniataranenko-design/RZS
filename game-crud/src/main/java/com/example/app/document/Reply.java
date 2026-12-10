package com.example.app.document;

import java.time.Instant;

/**
 * ВКЛАДЕНИЙ документ: відповідь на відгук. Окремої колекції немає — відповіді лежать
 * масивом {@code replies} усередині документа {@link Review} і читаються/пишуться разом з ним
 * (у Postgres для цього довелося б робити окрему таблицю, FK і JOIN).
 * Власного {@code @Id} не має: це не самостійний документ, а частина відгуку.
 */
public class Reply {

    private String author;
    private String text;
    private Instant createdAt;

    public Reply() {
    }

    public Reply(String author, String text, Instant createdAt) {
        this.author = author;
        this.text = text;
        this.createdAt = createdAt;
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
