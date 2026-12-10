package com.example.app;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Базовий клас для інтеграційних тестів з РЕАЛЬНИМИ PostgreSQL і MongoDB у Docker (Testcontainers).
 * <p>
 * Singleton-контейнер: запускається ОДИН раз на весь прогін тестів (static-блок)
 * і спільний для всіх класів-нащадків — це в рази швидше, ніж контейнер на кожен клас.
 * {@code @DynamicPropertySource} підставляє в Spring адресу/логін/пароль цього контейнера
 * замість localhost:5432 з application.properties. Liquibase на старті контексту створює
 * в ньому схему, VIEW і функцію — так само, як у «бойовій» БД.
 * <p>
 * Потрібен запущений Docker (Docker Desktop на Windows/macOS).
 */
public abstract class AbstractIntegrationTest {

    @SuppressWarnings("resource") // контейнер живе до кінця JVM, його зупиняє Testcontainers (Ryuk)
    protected static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    /** ПЗ 2.6: другий singleton-контейнер — MongoDB для відгуків. */
    @SuppressWarnings("resource")
    protected static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7");

    static {
        POSTGRES.start();
        MONGO.start();
    }

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.data.mongodb.uri", () -> MONGO.getReplicaSetUrl("games_test"));
    }
}
