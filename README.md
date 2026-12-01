# Практичне 1.3 — CRUD власної сутності: `Game` (відеоігри)

Предметна область — **каталог відеоігор**. Поля відрізняються від товарів еталона.

| Поле | Тип | Призначення |
|---|---|---|
| `id` | Long | задає сервер (AtomicLong) |
| `title` | String | назва |
| `developer` | String | студія-розробник |
| `releaseYear` | Integer | рік виходу |
| `genre` | String | жанр — **поле для фільтра** |
| `platform` | String | платформа (PC, PS5, Switch…) |
| `price` | BigDecimal | ціна, грн |
| `rating` | Double | оцінка 0–10 |
| `coverUrl` | String | посилання на обкладинку |

## Структура (шари з інтерфейсами на межах)

```
com.example.app
├── GameCrudApplication.java
├── domain/
│   └── Game.java                     # Крок 1 — доменна модель (без Spring)
├── web/
│   ├── GameController.java           # Крок 7 — 5 ендпоінтів + ?genre=
│   └── dto/
│       ├── GameCardDto.java          # Крок 2 — картка (перелік)
│       ├── GameDetailDto.java        #          деталі
│       └── GameRequest.java          #          вхідний, без id, з валідацією
├── service/
│   ├── GameService.java              # Крок 6 — інтерфейс
│   ├── GameServiceImpl.java          #          реалізація
│   └── mapper/
│       └── GameMapper.java           # Крок 5 — toCard / toDetail / toDomain
├── repository/
│   ├── GameRepository.java           # Крок 3 — інтерфейс
│   └── InMemoryGameRepository.java   #          ConcurrentHashMap + AtomicLong
├── config/
│   └── GameSeeder.java               # Крок 4 — 5 стартових ігор (ApplicationRunner)
└── exception/
    └── GameNotFoundException.java    # @ResponseStatus(NOT_FOUND) → 404
```

Залежності йдуть лише «згори вниз» через інтерфейси:
`GameController → GameService → GameRepository`, мапер — окремий компонент.
Назовні віддаються тільки DTO (`record`), доменний `Game` за межі сервісу не виходить.

## Ендпоінти

| Метод | URL | Відповідь |
|---|---|---|
| GET | `/api/games` (опційно `?genre=RPG`) | 200, список карток |
| GET | `/api/games/{id}` | 200 / 404 |
| POST | `/api/games` | 201 / 400 |
| PUT | `/api/games/{id}` | 200 / 404 / 400 |
| DELETE | `/api/games/{id}` | 204 / 404 |

Приклади `curl` — у [`requests.md`](requests.md).

## Запуск

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # macOS
./mvnw spring-boot:run        # або: mvn spring-boot:run
# якщо 8080 зайнятий:
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8081
```

Тести (MockMvc, усі 5 ендпоінтів + 404 + фільтр + валідація):

```bash
mvn test
```

## Самостійна робота — виконано

- [x] Повний CRUD
- [x] Фільтр за полем: `GET /api/games?genre=...` через `@RequestParam` (без урахування регістру)
- [x] Валідація `GameRequest`: `@NotBlank`, `@Positive`, `@PositiveOrZero`, `@DecimalMin/@DecimalMax`, `@Valid` у контролері; невалідний запит показано в `requests.md` (→ 400)
