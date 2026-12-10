package com.example.app.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Студія-розробник (таблиця {@code developers}).
 * <p>
 * ПЗ 2.5 (самостійна робота): раніше {@code developer} було звичайним рядком у {@link Game}.
 * Щоб показати проблему N+1 і її розв'язання, винесли розробника в окрему сутність зі зв'язком
 * {@code Game → Developer} (@ManyToOne). Назовні (JSON) нічого не змінилось: поле {@code developer}
 * як і раніше рядок з назвою студії.
 */
@Entity
@Table(name = "developers")
public class Developer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, unique = true)
    private String name;

    /** Порожній конструктор потрібен JPA. */
    public Developer() {
    }

    public Developer(Long id, String name) {
        this.id = id;
        this.name = name;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
