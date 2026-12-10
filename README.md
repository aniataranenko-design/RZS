# Spring Boot: CRUD власної сутності `Game` (відеоігри)

| Заняття | Що зроблено |
|---|---|
| ПЗ 1.3 | CRUD, шари з інтерфейсами, DTO, фільтр, валідація |
| ПЗ 1.5 | Модульні тести і `@WebMvcTest`, глобальна обробка помилок (`ErrorResponse`) |
| **ПЗ 2.3** | **PostgreSQL + JPA, Liquibase, пагінація й сортування, VIEW і функція, Testcontainers** |

Предметна область — **каталог відеоігор**; поля відрізняються від товарів еталона.

| Поле | Колонка БД | Тип | Призначення |
|---|---|---|---|
| `id` | `id` | BIGINT identity | генерує PostgreSQL |
| `title` | `title` | VARCHAR(255) | назва |
| `developer` | `developer` | VARCHAR(255) | студія |
| `releaseYear` | `release_year` | INT | рік виходу |
| `genre` | `genre` | VARCHAR(255) | жанр — **поле для фільтра** |
| `platform` | `platform` | VARCHAR(255) | платформа |
| `price` | `price` | NUMERIC(10,2) | ціна, грн |
| `rating` | `rating` | DOUBLE PRECISION | оцінка 0–10 |
| `coverUrl` | `cover_url` | VARCHAR(255) | обкладинка |

---

## Запуск

Потрібні **JDK 21** і **Docker Desktop**: на ньому працюють і база, і інтеграційні тести.

```bash
# 1. База даних
docker compose up -d

# 2. Застосунок (або ▶ біля main у GameCrudApplication в IDEA)
mvn spring-boot:run

# 3. Перевірка
curl "http://localhost:8081/api/games/page?page=0&size=5"
```

Під час першого старту Liquibase сам створює таблицю, 30 ігор, VIEW і функцію. Почати з чистої бази: `docker compose down -v`, потім `docker compose up -d`.

Тести: `mvn test`. В IDEA — панель **Maven → Lifecycle → test**. Docker має бути запущений.

Стару версію в пам'яті, без БД, можна запустити з профілем `inmemory`: `--spring.profiles.active=inmemory`.

Приклади запитів — у [`requests.md`](requests.md).

---

## Структура

```
src/main/java/com/example/app
├── domain/Game.java                          # @Entity @Table("games") — поля/гетери ті самі, що в Модулі 1
├── repository/
│   ├── GameRepository.java                   # НАШ контракт (інтерфейс) — від нього залежить сервіс
│   ├── InMemoryGameRepository.java           # Модуль 1, тепер @Profile("inmemory")
│   └── jpa/
│       ├── GameJpaRepository.java            # Spring Data: extends JpaRepository<Game, Long>
│       └── JpaGameRepositoryAdapter.java     # @Primary адаптер: GameRepository → GameJpaRepository
├── config/GameSeeder.java                    # тільки для inmemory (у БД дані дає Liquibase)
├── service/  GameService, GameServiceImpl, mapper/GameMapper
├── exception/GameNotFoundException.java
└── web/
    ├── GameController.java                   # + GET /page, /on-sale, /count
    ├── dto/  GameCardDto, GameDetailDto, GameRequest, PageDto
    └── error/ ErrorResponse, GlobalExceptionHandler

src/main/resources
├── application.properties                    # datasource, ddl-auto=validate, liquibase
├── application-inmemory.properties           # вимикає БД для профілю inmemory
└── db/changelog/
    ├── db.changelog-master.yaml
    └── changes/
        ├── 001-create-games.yaml             # createTable + індекс за genre
        ├── 002-seed-games.yaml               # insert 30 ігор
        └── 003-view-and-function.yaml        # VIEW games_on_sale + функція count_games_by_genre

src/test/java/com/example/app
├── AbstractIntegrationTest.java              # singleton PostgreSQLContainer + @DynamicPropertySource
├── service/GameServiceImplTest.java          # Mockito, без Spring і БД
├── repository/GameRepositoryIntegrationTest.java  # реальний Postgres: пагінація, сорт, фільтр, VIEW, функція
└── web/
    ├── GameControllerTest.java               # @WebMvcTest, сервіс — @MockBean
    └── GameApiIntegrationTest.java           # end-to-end через HTTP + реальний Postgres

docker-compose.yml                            # postgres:16-alpine
```

## Ендпоінти

| Метод | URL | Відповідь |
|---|---|---|
| GET | `/api/games` (опційно `?genre=`) | 200 — увесь список |
| GET | **`/api/games/page?genre=&page=&size=&sort=`** | 200 — `PageDto` |
| GET | `/api/games/{id}` | 200 / 404 / 400 |
| POST | `/api/games` | 201 / 400 |
| PUT | `/api/games/{id}` | 200 / 404 / 400 |
| DELETE | `/api/games/{id}` | 204 / 404 |
| GET | `/api/games/on-sale` | 200 — читання VIEW |
| GET | `/api/games/count?genre=` | 200 — виклик функції |

---

## Звіт ПЗ 2.3

### Що здати — виконано

1. ✅ CRUD `Game` працює на **PostgreSQL** (Docker, `docker-compose.yml`).
2. ✅ Схему й дані створює **Liquibase**: `createTable` + `insert` **30 записів**; `ddl-auto=validate`.
3. ✅ Ендпоінт **`/page`** з `?page=&size=&sort=` повертає власний **`PageDto`**: `content`, `page`, `size`, `totalElements`, `totalPages`.
4. ✅ **Фільтр** за жанром — похідний метод `findByGenreIgnoreCase(String, Pageable)`.
5. ✅ Integration-тести з реальним Postgres через **Testcontainers**: 18 тестів у двох класах, автономні.
6. ✅ У `requests.md` показано **сторінки `page=0` і `page=1`**, сортування, фільтр, VIEW і функцію.
7. ✅ Самостійна робота: **VIEW** `games_on_sale` і **функція** `count_games_by_genre`, обидві викликаються із застосунку.

### Критерії

- **DIP.** Сервіс і контролер працюють з інтерфейсом `GameRepository`. Під нього підставлено новий `JpaGameRepositoryAdapter`. Наявні методи сервісу й контролера не змінилися, лише додалися нові ендпоінти пагінації, VIEW і функції. Тест `activeImplementationIsJpaAdapter` перевіряє, що активна саме JPA-реалізація.
- **Схема повністю під Liquibase.** Hibernate нічого не створює, а лише перевіряє (`validate`). Якщо `@Column` не збігається з таблицею, застосунок не стартує. На чистій базі (`down -v` → `up`) усе створюється само.
- **`Page` з метаданими.** Сортування виконується в SQL (`ORDER BY ... LIMIT ... OFFSET`). Підрахунок `totalElements` робить окремий `count`-запит.
- **Тести автономні.** `@BeforeEach` викликає `deleteAll()`, і кожен тест сам створює свої записи: від сіду в 30 ігор вони не залежать.

### Тести

| Клас | Тип | К-сть | Потрібен Docker |
|---|---|---|---|
| `GameServiceImplTest` | модульний, Mockito | 11 | ні |
| `GameControllerTest` | `@WebMvcTest` + MockMvc | 17 | ні |
| `GameRepositoryIntegrationTest` | `@SpringBootTest` + Testcontainers | 8 | **так** |
| `GameApiIntegrationTest` | `@SpringBootTest` + MockMvc + Testcontainers | 10 | **так** |
| **Разом** | | **46** | |

Ключовий тест пагінації (`page_25games_size10_returnsTenItemsAndTotals`): створює 25 ігор, на запит `size=10` отримує 10 елементів, `totalElements=25` і `totalPages=3`. Третя сторінка (`page=2`) містить 5 записів.

### Що лишилося непокритим і чому

- **Пагінація в in-memory реалізації** спрощена (сортування лише за `id`) і окремими тестами не покрита. Ця реалізація лишена для історії та профілю `inmemory`, основна тепер JPA.
- **Сортування за неіснуючим полем** (`?sort=foo`) обробляється й дає 400. Тесту немає, бо точний тип винятку залежить від версії Spring Data.
- **Міграції окремо від застосунку** (наприклад, тест відкату `rollback`) не тестуються. Їх перевіряє сам старт контексту в інтеграційних тестах: якщо міграція зламана, усі вони впадуть.
- **Продуктивність на великих обсягах** (індекси, `Slice` замість `Page`) не вимірювалась. Для 30 записів це не має сенсу.

---

## Шпаргалка до усного опитування

**1. Як in-memory репозиторій замінено на JPA без зміни сервісу й контролера (DIP)?**
Сервіс залежить від нашого інтерфейсу `GameRepository`, а не від конкретного класу. Ми додали `GameJpaRepository extends JpaRepository<Game, Long>`: його реалізацію генерує Spring. Далі додали адаптер `JpaGameRepositoryAdapter implements GameRepository`, який делегує виклики в нього. Адаптер позначено `@Primary`, а стару in-memory реалізацію — `@Profile("inmemory")`. Spring підставляє в сервіс адаптер, а сервіс цього навіть «не помічає». Це інверсія залежностей: верхній шар залежить від абстракції, а не від деталей.

**2. Що таке `Pageable` і `Page<T>`, чим `Page` відрізняється від `Slice`?**
- `Pageable` — це запит сторінки: номер (з 0), розмір і сортування. Створюється як `PageRequest.of(page, size, sort)`.
- `Page<T>` — відповідь: вміст сторінки + `totalElements` + `totalPages`. Щоб їх знати, Spring робить **додатковий `count`-запит**.
- `Slice<T>` знає лише вміст і те, чи є **наступна** сторінка (`hasNext()`), без `count`. Тому він легший на великих таблицях і зручний для «нескінченної прокрутки», де загальна кількість не потрібна.

**3. Як `?page=&size=&sort=` перетворюється на `Pageable`?**
Spring Data Web (`PageableHandlerMethodArgumentResolver`) бачить у методі контролера параметр типу `Pageable` і збирає його з параметрів запиту:
- `page` — номер сторінки, з 0;
- `size` — розмір сторінки;
- `sort=price,desc` — сортування; кілька параметрів `sort` дають сортування за кількома полями.

Типові значення задає `@PageableDefault(size = 10, sort = "id")`, а `spring.data.web.pageable.max-page-size=100` обмежує розмір сторінки.

**4. Як працюють похідні методи (derived queries) і `@Query`?**
- **Derived query.** Spring розбирає **назву методу**: `findByGenreIgnoreCase(String genre, Pageable p)` дає `WHERE UPPER(genre) = UPPER(?)` + `ORDER BY` / `LIMIT` / `OFFSET` з `Pageable` + `count`-запит. Інші приклади: `findByPriceLessThan`, `findByTitleContainingIgnoreCase`, `countByGenre`.
- **`@Query` (JPQL).** Запит пишемо самі, але мовою **сутностей**, а не таблиць: `@Query("SELECT g FROM Game g WHERE (:genre IS NULL OR g.genre = :genre)")`. Такий запит зручний для опційних параметрів. Для `Page` можна задати окремий `countQuery`.
- **`@Query(nativeQuery = true)`.** Це «справжній» SQL конкретної СУБД. Так ми читаємо VIEW і викликаємо функцію.

**5. Навіщо VIEW і збережена функція, і як їх викликати з JPA?**
- **VIEW** — збережений іменований `SELECT`, який читається як таблиця. Він ховає складний запит і дає стабільний «зріз» даних. У нас `games_on_sale` — ігри дешевші за 500 грн. Читаємо так: `@Query(value = "SELECT ... FROM games_on_sale", nativeQuery = true)`.
- **Збережена функція** — код, що виконується **в самій БД** і повертає значення: обчислення відбувається поруч із даними. У нас `count_games_by_genre(text)`. Викликаємо так: `@Query(value = "SELECT count_games_by_genre(:genre)", nativeQuery = true)`.
- Обидва об'єкти створює міграція `003-view-and-function.yaml`.

**6. Liquibase: changelog, changeSet, `DATABASECHANGELOG`, checksum**
- **changelog** — файл зі списком змін. Головний (`db.changelog-master.yaml`) підключає решту через `include`.
- **changeSet** — одна атомарна зміна з `id` + `author`.
- Застосовані changeSet'и Liquibase записує в таблицю `DATABASECHANGELOG` разом із **контрольною сумою (MD5)**, тому при наступному старті вони не виконуються вдруге. Таблиця `DATABASECHANGELOGLOCK` не дає двом екземплярам застосунку мігрувати одночасно.
- **Якщо змінити вже застосований changeSet**, контрольна сума не збігається, і застосунок падає з `ValidationFailedException: ... checksum changed`. Тому нові дані додаються лише **новим** changeSet'ом (наприклад, `004-seed-more-games.yaml`), а наявні не редагуються.

**7. Чому `ddl-auto=validate`, а не `update`?**
`update` змінює схему непередбачувано, не видаляє старе й не версіонується. У проді схема має змінюватися лише контрольованими міграціями. `validate` гарантує, що код (`@Entity`) і схема (Liquibase) не розійшлися.

**8. Testcontainers — навіщо?**
Тести запускаються на **справжньому** PostgreSQL 16, а не на H2. Тож перевіряються і VIEW, і функція, і поведінка конкретної СУБД. Контейнер singleton (один на всі тести), а `@DynamicPropertySource` підставляє його адресу в Spring.
