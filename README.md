# Spring Boot: CRUD власної сутності `Game` (відеоігри)

- **ПЗ 1.3** — CRUD, шари, DTO, сидер, фільтр, валідація.
- **ПЗ 1.5** — модульні та інтеграційні тести, глобальна обробка помилок.

Предметна область — **каталог відеоігор**; поля відрізняються від товарів еталона.

| Поле | Тип | Призначення |
|---|---|---|
| `id` | Long | задає сервер (AtomicLong) |
| `title` | String | назва |
| `developer` | String | студія-розробник |
| `releaseYear` | Integer | рік виходу |
| `genre` | String | жанр — **поле для фільтра** |
| `platform` | String | платформа |
| `price` | BigDecimal | ціна, грн |
| `rating` | Double | оцінка 0–10 |
| `coverUrl` | String | обкладинка |

## Структура

```
src/main/java/com/example/app
├── GameCrudApplication.java
├── domain/Game.java
├── repository/
│   ├── GameRepository.java              # інтерфейс (+ deleteAll для тестів)
│   └── InMemoryGameRepository.java      # ConcurrentHashMap + AtomicLong
├── config/GameSeeder.java               # 5 стартових ігор
├── service/
│   ├── GameService.java / GameServiceImpl.java
│   └── mapper/GameMapper.java
├── exception/GameNotFoundException.java # без @ResponseStatus — статус задає handler
└── web/
    ├── GameController.java              # /api/games
    ├── dto/ GameCardDto, GameDetailDto, GameRequest
    └── error/
        ├── ErrorResponse.java           # єдиний формат помилки
        └── GlobalExceptionHandler.java  # @RestControllerAdvice

src/test/java/com/example/app
├── service/GameServiceImplTest.java     # модульний, Mockito (repo + mapper — mock)
└── web/
    ├── GameControllerTest.java          # @WebMvcTest + MockMvc + jsonPath, сервіс — @MockBean
    └── GameApiIntegrationTest.java      # @SpringBootTest end-to-end, нічого не мокаємо
```

## Ендпоінти

| Метод | URL | Відповідь |
|---|---|---|
| GET | `/api/games` (опційно `?genre=RPG`) | 200 |
| GET | `/api/games/{id}` | 200 / 404 / 400 |
| POST | `/api/games` | 201 / 400 |
| PUT | `/api/games/{id}` | 200 / 404 / 400 |
| DELETE | `/api/games/{id}` | 204 / 404 |

Приклади `curl` — у [`requests.md`](requests.md). Застосунок працює на порту **8081**.

## Формат помилок

Усі помилки повертаються в однаковому вигляді (`ErrorResponse`):

```json
{ "status": 404, "error": "Not Found", "message": "Game with id 999 not found", "details": [] }
```

| Виняток | Статус | `details` |
|---|---|---|
| `GameNotFoundException` | 404 | `[]` |
| `MethodArgumentNotValidException` (`@Valid`) | 400 | `["поле: повідомлення", ...]` |
| `HttpMessageNotReadableException` (зламаний JSON) | 400 | `[]` |
| `MethodArgumentTypeMismatchException` (`/api/games/abc`) | 400 | `[]` |

## Запуск

- Застосунок: запустити `GameCrudApplication` в IntelliJ IDEA (або `mvn spring-boot:run`).
- Тести: ПКМ на `src/test/java` → **Run 'All Tests'** (або `mvn test`).
- JDK — **21** (Mockito не працює на новіших JDK, напр. 25).

---

## Звіт про тестування (ПЗ 1.5)

**Разом: 27 тестів** — 9 модульних, 13 slice-тестів контролера, 5 end-to-end. Усі зелені.

### Що покрито

| Сценарій | Сервіс (Mockito) | Контролер (`@WebMvcTest`) | End-to-end (`@SpringBootTest`) |
|---|:-:|:-:|:-:|
| GET список → 200 | ✅ | ✅ `jsonPath` полів | ✅ |
| GET список з фільтром `?genre=` | ✅ (без урахування регістру) | ✅ параметр доходить до сервісу | ✅ |
| GET список, коли порожньо | — | — | ✅ |
| GET `/{id}` → 200 з деталями | ✅ | ✅ | ✅ |
| GET `/{id}` неіснуючий → 404 + тіло помилки | ✅ виняток | ✅ `$.status`, `$.error`, `$.message`, `$.details` | ✅ |
| GET `/abc` → 400 | — | ✅ | — |
| POST валідний → 201 з `id` від сервера | ✅ | ✅ | ✅ |
| POST невалідний → 400, `$.details` масив | — | ✅ (+ сервіс не викликається) | ✅ (5 помилок) |
| POST зламаний JSON → 400 | — | ✅ | — |
| PUT існуючий → 200, `id` береться зі шляху | ✅ | ✅ | ✅ |
| PUT неіснуючий → 404 (і `save` не викликається) | ✅ | ✅ | — |
| PUT невалідний → 400 | — | ✅ | — |
| DELETE → 204 | ✅ | ✅ | ✅ |
| DELETE неіснуючий → 404 | ✅ | ✅ | ✅ (після видалення → 404) |

### Що лишилося непокритим і чому

- **`InMemoryGameRepository` і `GameMapper` окремими модульними тестами.** Їхня логіка тривіальна (put/get/remove у мапі, копіювання полів) і повністю проходить через end-to-end тест. Репозиторій у Модулі 2 замінить Spring Data JPA, тож тести на in-memory реалізацію швидко застаріють.
- **`GameSeeder`.** Він лише наповнює демо-дані. В end-to-end тестах сховище свідомо очищається (`deleteAll`), щоб тести не залежали від сіду.
- **Конкурентний доступ** (кілька одночасних запитів, унікальність `id`). `ConcurrentHashMap` і `AtomicLong` потокобезпечні самі собою, а багатопотокові тести складні й нестабільні — для навчального in-memory сховища це зайве.
- **Невідомий URL і невідповідний HTTP-метод** (наприклад, `PATCH /api/games/1`). Для них окремі обробники не писалися, тож Spring повертає свою стандартну відповідь, а не `ErrorResponse`. Це поза рамками завдання (вимагалися 404 і 400).
- **Непередбачені помилки 500.** У коді немає місць, що їх штучно породжують, а загальний `@ExceptionHandler(Exception.class)` перехопив би й стандартні 404/405 Spring, тому його свідомо не додавали.
- **Межові значення валідації** (`rating = 0` чи `10`, дуже довгі рядки). Перевіряється лише сам факт, що валідація спрацьовує; перевіряти правила `jakarta.validation` поле за полем означало б тестувати бібліотеку, а не наш код.
