package com.example.app.domain;

import java.math.BigDecimal;

/**
 * Доменна модель: відеогра.
 * Чистий Java-клас без Spring-анотацій.
 * Поле {@code genre} використовується для фільтра GET /api/games?genre=...
 */
public class Game {

    private Long id;
    private String title;
    private String developer;
    private Integer releaseYear;
    private String genre;
    private String platform;
    private BigDecimal price;
    private Double rating;      // 0.0 – 10.0
    private String coverUrl;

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
