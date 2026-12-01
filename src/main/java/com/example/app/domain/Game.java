package com.example.app.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Доменна модель і JPA-сутність: відеогра (таблиця {@code games}).
 * <p>
 * Модуль 2: додано лише JPA-анотації (це не Spring, а стандарт Jakarta Persistence).
 * Поля, конструктори й гетери/сетери не змінилися — тому сервіс і контролер працюють як раніше.
 * Схему таблиці створює Liquibase (001-create-games.yaml), Hibernate її лише перевіряє (validate).
 */
@Entity
@Table(name = "games")
public class Game {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // id генерує сама БД (identity-колонка)
    private Long id;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "developer", nullable = false)
    private String developer;

    @Column(name = "release_year", nullable = false)
    private Integer releaseYear;

    @Column(name = "genre", nullable = false)
    private String genre;

    @Column(name = "platform")
    private String platform;

    @Column(name = "price", precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "rating")
    private Double rating;      // 0.0 – 10.0

    @Column(name = "cover_url")
    private String coverUrl;

    /** Порожній конструктор потрібен JPA (Hibernate створює об'єкт через нього). */
    public Game() {
    }

    public Game(Long id, String title, String developer, Integer releaseYear, String genre,
                String platform, BigDecimal price, Double rating, String coverUrl) {
        this.id = id;
        this.title = title;
        this.developer = developer;
        this.releaseYear = releaseYear;
        this.genre = genre;
        this.platform = platform;
        this.price = price;
        this.rating = rating;
        this.coverUrl = coverUrl;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDeveloper() { return developer; }
    public void setDeveloper(String developer) { this.developer = developer; }

    public Integer getReleaseYear() { return releaseYear; }
    public void setReleaseYear(Integer releaseYear) { this.releaseYear = releaseYear; }

    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }

    public String getPlatform() { return platform; }
    public void setPlatform(String platform) { this.platform = platform; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }

    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }
}
