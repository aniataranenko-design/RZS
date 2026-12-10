# Spring Boot: CRUD власної сутності `Game` (відеоігри)

| Заняття | Що зроблено |
|---|---|
| ПЗ 1.3 | CRUD, шари з інтерфейсами, DTO, фільтр, валідація |
| ПЗ 1.5 | Модульні тести і `@WebMvcTest`, глобальна обробка помилок (`ErrorResponse`) |
| ПЗ 2.3 | PostgreSQL + JPA, Liquibase, пагінація й сортування, VIEW і функція, Testcontainers |
| ПЗ 2.5 | Повнотекстовий пошук (`tsvector` + GIN + тригер), фільтр, тести `@DataJpaTest`, N+1 і `@EntityGraph` |
| **ПЗ 2.6** | **MongoDB: колекція відгуків `reviews` поруч із PostgreSQL (polyglot persistence), під-ресурс `/api/games/{id}/reviews`, вкладені відповіді, тести на `MongoDBContainer`** |

Предметна область — **каталог відеоігор**; поля відрізняються від товарів еталона.

| Поле | Колонка БД | Тип | Призначення |
|---|---|---|---|
| `id` | `id` | BIGINT identity | генерує PostgreSQL |
| `title` | `title` | VARCHAR(255) | назва |
| `developer` | `developer_id` → `developers.name` | BIGINT FK → VARCHAR(255) | студія (з ПЗ 2.5 — окрема сутність `Developer`, зв'язок `@ManyToOne`; у JSON лишається рядком) |
| *(службова)* | `search_vector` | tsvector | для повнотекстового пошуку; у `@Entity` **не мапиться** |
| `releaseYear` | `release_year` | INT | рік виходу |
| `genre` | `genre` | VARCHAR(255) | жанр — **поле для фільтра** |
| `platform` | `platform` | VARCHAR(255) | платформа |
| `price` | `price` | NUMERIC(10,2) | ціна, грн |
| `rating` | `rating` | DOUBLE PRECISION | оцінка 0–10 |
| `coverUrl` | `cover_url` | VARCHAR(255) | обкладинка |

---

## Запуск

Потрібні **JDK 21** і **Docker Desktop**: на ньому працюють і бази, і інтеграційні тести.

```bash
# 1. Бази даних: PostgreSQL (ігри) + MongoDB (відгуки, ПЗ 2.6)
docker compose up -d

# 2. Застосунок (або ▶ біля main у GameCrudApplication в IDEA)
mvn spring-boot:run

# 3. Перевірка
curl "http://localhost:8081/api/games/page?page=0&size=5"
```

Без запущеної MongoDB застосунок не стартує (індекси колекції створюються при старті) — переконайся, що `docker compose ps` показує **обидва** контейнери: `games-postgres` і `games-mongo`.

Під час першого старту Liquibase сам створює таблицю, 30 ігор, VIEW і функцію. Почати з чистої бази: `docker compose down -v`, потім `docker compose up -d`.

Тести: `mvn test`. В IDEA — панель **Maven → Lifecycle → test**. Docker має бути запущений.

Стару версію в пам'яті, без БД (і без відгуків — вони потребують Mongo), можна запустити з профілем `inmemory`: `--spring.profiles.active=inmemory`.

Приклади запитів — у [`requests.md`](requests.md).

---

## Структура

```
src/main/java/com/example/app
├── domain/Game.java                          # @Entity @Table("games"); developer — @ManyToOne(LAZY) → Developer
├── domain/Developer.java                     # @Entity @Table("developers") — студія (ПЗ 2.5)
├── repository/
│   ├── GameRepository.java                   # НАШ контракт (інтерфейс) — від нього залежить сервіс
│   ├── InMemoryGameRepository.java           # Модуль 1, тепер @Profile("inmemory")
│   ├── jpa/
│   │   ├── GameJpaRepository.java            # Spring Data + @EntityGraph + нативний FTS-запит
│   │   ├── DeveloperJpaRepository.java       # findByName (find-or-create студії)
│   │   └── JpaGameRepositoryAdapter.java     # @Primary адаптер: GameRepository → GameJpaRepository
│   └── mongo/ReviewRepository.java           # ПЗ 2.6: MongoRepository<Review,String> + похідні запити
├── document/
│   ├── Review.java                           # ПЗ 2.6: @Document("reviews"), gameId — звичайне поле (не FK)
│   └── Reply.java                            # вкладений документ: елемент масиву replies
├── event/GameDeletedEvent.java               # ПЗ 2.6: сигнал для каскаду Postgres → Mongo
├── config/GameSeeder.java                    # тільки для inmemory (у БД дані дає Liquibase)
├── service/  GameService, GameServiceImpl, mapper/GameMapper
│             ReviewService, ReviewServiceImpl, ReviewCleanupListener, mapper/ReviewMapper   # ПЗ 2.6
├── exception/  GameNotFoundException, ReviewNotFoundException
└── web/
    ├── GameController.java                   # + GET /page, /search, /on-sale, /count
    ├── ReviewController.java                 # ПЗ 2.6: /api/games/{id}/reviews, /api/reviews/search
    ├── dto/  GameCardDto, GameDetailDto, GameRequest, PageDto, ReviewRequest, ReplyRequest, ReviewDto, ReplyDto
    └── error/ ErrorResponse, GlobalExceptionHandler

src/main/resources
├── application.properties                    # datasource, ddl-auto=validate, liquibase, spring.data.mongodb.uri
├── application-inmemory.properties           # вимикає БД для профілю inmemory
├── application-sqllog.properties             # профіль sqllog: показує SQL Hibernate (демо N+1)
└── db/changelog/
    ├── db.changelog-master.yaml
    └── changes/
        ├── 001-create-games.yaml             # createTable + індекс за genre
        ├── 002-seed-games.yaml               # insert 30 ігор
        ├── 003-view-and-function.yaml        # VIEW games_on_sale + функція count_games_by_genre
        ├── 004-developers.yaml               # таблиця developers + перенесення даних + FK; VIEW із студією
        └── 005-fulltext-search.yaml          # search_vector + тригер + початкове заповнення + GIN-індекс

src/test/java/com/example/app
├── AbstractIntegrationTest.java              # singleton PostgreSQLContainer + MongoDBContainer + @DynamicPropertySource
├── service/GameServiceImplTest.java          # Mockito, без Spring і БД
├── service/ReviewServiceImplTest.java        # ПЗ 2.6: Mockito, обидва репозиторії підмінено
├── repository/GameRepositoryDataJpaTest.java      # ПЗ 2.5: @DataJpaTest + Testcontainers (пагінація, фільтр, FTS, релевантність, N+1)
├── repository/ReviewRepositoryMongoTest.java      # ПЗ 2.6: @DataMongoTest + MongoDBContainer + @ServiceConnection
├── repository/GameRepositoryIntegrationTest.java  # реальний Postgres через @SpringBootTest: пагінація, сорт, фільтр, VIEW, функція
└── web/
    ├── GameControllerTest.java               # @WebMvcTest, сервіс — @MockBean
    ├── ReviewControllerTest.java             # ПЗ 2.6: @WebMvcTest відгуків
    ├── ReviewApiIntegrationTest.java         # ПЗ 2.6: end-to-end, РЕАЛЬНІ Postgres + MongoDB
    └── GameApiIntegrationTest.java           # end-to-end через HTTP + реальний Postgres

docker-compose.yml                            # postgres:16-alpine + mongo:7
```

## Ендпоінти

| Метод | URL | Відповідь |
|---|---|---|
| GET | `/api/games` (опційно `?genre=`) | 200 — увесь список |
| GET | **`/api/games/page?genre=&page=&size=&sort=`** | 200 — `PageDto` |
| GET | **`/api/games/search?q=`** | 200 — повнотекстовий пошук, за релевантністю |
| GET | `/api/games/{id}` | 200 / 404 / 400 |
| POST | `/api/games` | 201 / 400 |
| PUT | `/api/games/{id}` | 200 / 404 / 400 |
| DELETE | `/api/games/{id}` | 204 / 404 (+ видаляє відгуки гри з MongoDB) |
| POST | **`/api/games/{id}/reviews`** | 201 / 404 (гри немає) / 400 |
| GET | **`/api/games/{id}/reviews`** | 200 — найновіші першими / 404 |
| DELETE | **`/api/games/{id}/reviews/{reviewId}`** | 204 / 404 |
| POST | `/api/games/{id}/reviews/{reviewId}/replies` | 201 — вкладена відповідь (самостійна) / 404 / 400 |
| GET | `/api/reviews/search?replyAuthor=` | 200 — запит по вкладеному полю (самостійна) |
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

---

## Звіт ПЗ 2.5 — складні запити, пагінація і пошук

### Що здати — виконано

1. ✅ **Пагінація й сортування** `/page?page=&size=&sort=` → `PageDto` поверх `Page<T>` (з ПЗ 2.3, картки тепер ще й зі студією).
2. ✅ **Повнотекстовий пошук** `/search?q=`: міграція `005-fulltext-search.yaml` — стовпець `search_vector tsvector`, **GIN-індекс**, **тригер** `BEFORE INSERT OR UPDATE`, початкове заповнення; нативний запит із `@@` і сортуванням за `ts_rank`.
3. ✅ **Фільтр** за жанром — похідний метод `findByGenreIgnoreCase(String, Pageable)` (з ПЗ 2.3), перевіряється тепер і на рівні БД.
4. ✅ **Тести репозиторію** `@DataJpaTest` + Testcontainers (`GameRepositoryDataJpaTest`) — проти реального PostgreSQL, автономні.
5. ✅ У `requests.md`: сторінки `page=0` і `page=1`, пошук за словом і за кількома словами, фільтр.
6. ✅ Самостійна: **N+1** показано й усунено (`@EntityGraph`), **тест релевантності** (`ts_rank` ставить збіг у назві вище за збіг у студії).

### Як влаштований пошук

- Індексується **назва** (вага `A`) та **студія + жанр + платформа** (вага `B`). Конфігурація `'simple'` — слова в нижньому регістрі, без стемінгу (для української вбудованої мовної конфігурації немає).
- `plainto_tsquery('simple', :q)` перетворює сирий текст на `tsquery` зі зв'язкою «І»: «`rpg projekt`» = «є слово rpg І є слово projekt».
- Нативний запит повертає лише **id у порядку релевантності**; самі ігри (разом зі студіями) адаптер довантажує другим запитом `findByIdIn` з `@EntityGraph`, бо нативний запит не вміє fetch-граф, а LAZY-студія без нього дала б N+1 (або `LazyInitializationException` — `open-in-view` вимкнено).
- Тригер сам оновлює вектор — застосунок про `search_vector` нічого не знає. **Обмеження:** якщо перейменувати студію в `developers`, вектори її ігор оновляться лише при наступному UPDATE гри (тригер висить на `games`).

### Самостійна: N+1 — як побачити і прибрати

Щоб сутність мала зв'язок, студію винесено з рядка в окрему таблицю (`004-developers.yaml` переносить дані з `games.developer`, нічого не втрачаючи). `Game.developer` — `@ManyToOne(fetch = LAZY)`, а картка (`GameCardDto`) показує назву студії, тож мапер **читає зв'язок кожної гри**.

**Автоматично (тест).** `GameRepositoryDataJpaTest.nPlusOne_lazyAccess_runsOneQueryPerGame_whileEntityGraphNeedsOne` рахує SQL-запити через `Statistics` Hibernate: для 5 ігор зі звичайним запитом — **1 + 5 = 6**, з `@EntityGraph` — **1**.

**У логах застосунку.**

```bash
docker compose up -d
mvn spring-boot:run -Dspring-boot.run.profiles=sqllog     # профіль sqllog вмикає show-sql
curl "http://localhost:8081/api/games/page?size=5"
```

*Після* (так є зараз, у `GameJpaRepository` стоїть `@EntityGraph(attributePaths = {"developer"})`) в консолі приблизно такі рядки — **один** запит із `join`, плюс `count` для `totalElements`:

```
Hibernate: select g1_0.id, ..., d1_0.id, d1_0.name from games g1_0 join developers d1_0 on d1_0.id=g1_0.developer_id order by g1_0.id ...
Hibernate: select count(g1_0.id) from games g1_0
```

*До* — закоментуйте `@EntityGraph` над `Page<Game> findAll(Pageable pageable)` у `GameJpaRepository`, перезапустіть і повторіть `curl`: після списку піде **по одному `select ... from developers where id=?` на кожну з 5 ігор** (1 + N):

```
Hibernate: select g1_0.id, ... from games g1_0 order by g1_0.id ...
Hibernate: select count(g1_0.id) from games g1_0
Hibernate: select d1_0.id, d1_0.name from developers d1_0 where d1_0.id=?
Hibernate: select d1_0.id, d1_0.name from developers d1_0 where d1_0.id=?
... (ще 3 рази)
```

(Точні аліаси й списки колонок залежать від версії Hibernate — суть у кількості запитів. Для звіту зробіть скріншот свого логу «до» і «після», потім поверніть `@EntityGraph` назад.)

### Тести

| Клас | Тип | К-сть | Потрібен Docker |
|---|---|---|---|
| `GameServiceImplTest` | модульний, Mockito | 13 | ні |
| `GameControllerTest` | `@WebMvcTest` + MockMvc | 19 | ні |
| `GameRepositoryDataJpaTest` | **`@DataJpaTest`** + Testcontainers | 13 | **так** |
| `GameRepositoryIntegrationTest` | `@SpringBootTest` + Testcontainers | 8 | **так** |
| `GameApiIntegrationTest` | `@SpringBootTest` + MockMvc + Testcontainers | 15 | **так** |
| **Разом** | | **68** | |

`GameRepositoryDataJpaTest` покриває: пагінацію (розмір, дві різні сторінки, сортування), фільтр за жанром, пошук (за словом а не підрядком, кілька слів, поля студії/жанру, порожній результат, тригер при UPDATE), **релевантність** і **N+1**.

### Критерії

- **`Page<T>` з метаданими, сортування** — `?sort=price,desc` виконується в SQL.
- **Пошук за словом**, а не підрядком; ранжування за `ts_rank`; кілька слів звужують результат.
- **Схема повністю під Liquibase**, `ddl-auto: validate`; на чистій базі все створюється само. Нові зміни — лише **новими** changeSet'ами (004, 005): 001–003 не чіпали, тож checksum не ламається.
- **Тести проти реального PostgreSQL** (`@AutoConfigureTestDatabase(replace = NONE)`), автономні: `@DataJpaTest` відкочує транзакцію після кожного тесту, а `@BeforeEach` лише чистить стартовий сід у цій же транзакції.
- Ryuk (прибиральник Testcontainers) вимкнено в `pom.xml` (`TESTCONTAINERS_RYUK_DISABLED`) — для Rancher Desktop; на Docker Desktop теж працює.

### Шпаргалка до усного опитування (ПЗ 2.5)

**1. `Pageable`, `Page<T>`, і як `?page=&size=&sort=` стають `Pageable`?**
`Pageable` — запит сторінки (номер з 0, розмір, сортування), `Page<T>` — відповідь: вміст + `totalElements` + `totalPages` (для цього Spring робить додатковий `count`-запит; `Slice` його не робить і знає лише, чи є наступна сторінка). Параметри запиту перетворює на `Pageable` Spring Data Web (`PageableHandlerMethodArgumentResolver`) — достатньо мати `Pageable` параметром методу контролера: `page`, `size`, `sort=поле,asc|desc` (кілька `sort` — кілька полів). Типові значення — `@PageableDefault`, стеля розміру — `spring.data.web.pageable.max-page-size`. Назовні віддаємо власний `PageDto`, а не Spring-тип.

**2. Чим повнотекстовий пошук кращий за `LIKE`?**
- `LIKE '%kni%'` шукає **підрядок** (знайде «Knight», але й зайве), не може використати звичайний B-tree індекс при ведучому `%` → сканує всю таблицю, не вміє **ранжувати** за релевантністю.
- FTS шукає **за словами**: документ заздалегідь розібрано на лексеми (`tsvector`), запит — `tsquery`; оператор `@@` перевіряє відповідність; `ts_rank` дає оцінку, за якою сортуємо; **GIN-індекс** («слово → рядки») прискорює пошук на великих таблицях; кілька слів поєднуються логічним «І»; можна враховувати мову (стемінг) і ваги полів.
- Тригер тримає `search_vector` актуальним при кожному INSERT/UPDATE.

**3. Навіщо нативний запит для FTS?**
JPQL (мова сутностей) не знає операторів `@@`, функцій `plainto_tsquery`, `ts_rank` — вони специфічні для PostgreSQL. Тому `@Query(nativeQuery = true)` — «справжній» SQL. Ціна: запит прив'язаний до СУБД, а результат-сутність не підтримує `@EntityGraph` (тому ми беремо id, а ігри довантажуємо окремо).

**4. Похідні методи і `@Query` для фільтра.**
Derived query — Spring будує запит із **назви методу** (`findByGenreIgnoreCase(genre, pageable)` → `WHERE UPPER(genre)=UPPER(?)` + пагінація + `count`). `@Query` — пишемо JPQL самі, напр. з опційним параметром `(:p IS NULL OR g.genre = :p)`. Граблі з ПЗ 2.1: nullable-параметр не обгортати в `LOWER/CONCAT` у JPQL на Postgres — патерн `%…%` будувати в коді, а в запиті `LIKE CAST(:pattern AS string)`.

**5. Що робить `@DataJpaTest` і навіщо `@AutoConfigureTestDatabase(replace = NONE)`?**
`@DataJpaTest` піднімає лише JPA-«зріз» (сутності, Spring Data репозиторії, Liquibase, `TestEntityManager`) — без контролерів і сервісів, тому швидко. За замовчуванням він **підміняє** БД на вбудовану in-memory (H2). `replace = NONE` це забороняє, і тест іде у **реальний** PostgreSQL із Testcontainers (`@ServiceConnection` сам підставляє url/логін/пароль) — інакше `tsvector`, `@@`, тригер просто не запрацювали б.

**6. Чому тести репозиторію автономні?**
Кожен тест у `@DataJpaTest` виконується в транзакції, яка **відкочується** в кінці, тож зміни не «течуть» між тестами. Кожен тест сам готує свої дані (через `TestEntityManager`) і перевіряє лише їх — не покладається на стартовий сід Liquibase й на конкретні `id`.

**7. Що таке N+1 і як його прибрати?**
Список з N ігор = **1** запит на `games` + **N** запитів на студії, бо `@ManyToOne(LAZY)` дає порожній проксі, який довантажується окремим `SELECT` при першому зверненні (мапер читає `getDeveloper().getName()` кожної гри). Лікування — завантажити зв'язок разом зі списком: `@EntityGraph(attributePaths = {"developer"})` на методі репозиторію (або `JOIN FETCH` у `@Query`) — Hibernate робить **один** запит із `JOIN`. У `attributePaths` — **назви полів Java-сутності**, а не стовпців; кілька полів через кому, вкладені через крапку (`"author.country"`); беріть лише потрібне, бо кожен шлях додає `JOIN`.

---

## Звіт ПЗ 2.6 — MongoDB: документна колекція у власному проєкті

### Що здати — виконано

1. ✅ **MongoDB у Docker** — сервіс `mongo:7` у `docker-compose.yml` (порт 27017, volume), залежність `spring-boot-starter-data-mongodb`, `spring.data.mongodb.uri=mongodb://localhost:27017/games`.
2. ✅ **Документ** `Review` (`@Document("reviews")`, `@Id String id`) з посиланням `gameId` на гру з PostgreSQL — звичайне поле, не FK.
3. ✅ **`ReviewRepository extends MongoRepository<Review, String>`** — повний CRUD «з коробки» і похідні методи `findByGameIdOrderByCreatedAtDesc`, `findByRepliesAuthor`, `countByGameId`, `deleteByGameId`.
4. ✅ **Ендпоінти під-ресурсу** `/api/games/{id}/reviews`: створення (201; **404**, якщо гри немає в Postgres), список (новіші першими), видалення. Назовні — DTO, а не документ; `@Valid` на вхідному DTO → 400.
5. ✅ **Перевірка в сервісі**: перед будь-якою операцією `ReviewServiceImpl` питає Postgres, чи існує гра, інакше `GameNotFoundException` → 404.
6. ✅ **Тест шару Mongo** — `ReviewRepositoryMongoTest`: `@DataMongoTest` + `MongoDBContainer("mongo:7")` + `@ServiceConnection`; автономний (`@BeforeEach deleteAll()`). Окремо end-to-end `ReviewApiIntegrationTest` на двох контейнерах (спільний `AbstractIntegrationTest`).
7. ✅ **README**: чому відгуки в Mongo (нижче). **`requests.md`**: додавання, список (новіші першими), 404 на неіснуючу гру, 400 на порожній текст, відповідь, пошук по вкладеному полю.
8. ✅ **Самостійна**: **вкладені документи** — `Review.replies` (масив `Reply` усередині документа) і запит по вкладеному полю `replies.author` (`findByRepliesAuthor`).

### Чому відгуки в MongoDB, а ігри — в PostgreSQL

| | Ігри (`Game`) → PostgreSQL | Відгуки (`Review`) → MongoDB |
|---|---|---|
| Структура | жорстка, зв'язана: студія — окрема таблиця, FK, пошук, VIEW | вільна: короткий текст + оцінка; завтра додамо теги чи скріншоти — без міграцій |
| Зв'язки | є: гра ↔ студія, JOIN-и | немає: відгук читають **цілком**, разом із відповідями |
| Читання | складні запити, фільтри, агрегати, FTS | один запит: «відгуки гри, нові першими» (індекс `gameId + createdAt`) |
| Запис | рідкий, потрібні транзакції та цілісність | багато коротких вставок, масив відповідей росте всередині документа |
| Зайве тут | — | транзакції на кілька таблиць, JOIN-и, схема з міграціями |

Відгук і його відповіді — це **агрегат**: у реляційній моделі це дві таблиці з FK і `JOIN` на кожне читання; у документі — один запис, який читається й пишеться разом. Саме такі дані — «документ», і саме тому вони в Mongo.

### Як це виглядає в базі

```json
{
  "_id": "665f1c...",            // ObjectId, генерує Mongo
  "gameId": 1,                   // id гри в PostgreSQL — просто число, НЕ зовнішній ключ
  "author": "Anna", "text": "Чудова гра", "rating": 9, "playtimeHours": 40,
  "createdAt": "2025-06-04T10:15:30.123Z",
  "replies": [                   // вкладені документи
    { "author": "Bohdan", "text": "Згоден", "createdAt": "..." }
  ]
}
```

Подивитись зсередини: `docker exec -it games-mongo mongosh games --eval "db.reviews.find().pretty()"`.

### Як зберігається цілісність без FK

Між PostgreSQL і MongoDB **зовнішнього ключа не існує** — це різні сервери з різними рушіями. Тому консистентність тримає **код**:

- **Створення/читання/видалення відгуку** — `ReviewServiceImpl` спершу робить `games.findById(gameId)` у Postgres; немає гри → `GameNotFoundException` → 404, у Mongo нічого не пишеться.
- **Видалення гри** — `GameServiceImpl.delete` після видалення з Postgres публікує `GameDeletedEvent`; `ReviewCleanupListener` видаляє всі відгуки гри (`deleteByGameId`). Це **не** одна транзакція на дві бази: спершу Postgres, потім Mongo. Якщо Mongo впаде посередині, лишаться «осиротілі» відгуки — через API вони недосяжні (гри вже немає), а в продакшені їх добирає фонове очищення або патерн outbox. Це свідомий компроміс **eventual consistency**.
- Відгук має належати саме тій грі, в чийому URL його видаляють (`gameId` порівнюється) — інакше 404.

### Тести

| Клас | Тип | К-сть | Потрібен Docker |
|---|---|---|---|
| `ReviewServiceImplTest` | модульний, Mockito (обидва репозиторії — mock) | 12 | ні |
| `ReviewControllerTest` | `@WebMvcTest` + MockMvc | 13 | ні |
| `ReviewRepositoryMongoTest` | **`@DataMongoTest`** + `MongoDBContainer` + `@ServiceConnection` | 10 | **так** |
| `ReviewApiIntegrationTest` | `@SpringBootTest` + MockMvc, реальні Postgres і MongoDB | 11 | **так** |
| `GameServiceImplTest` | +2 тести: подія при видаленні | 15 | ні |

Разом із попередніми ПЗ очікується **114** тестів (було 66).

### Шпаргалка до усного опитування (ПЗ 2.6)

**1. Коли документна БД доречна, а коли краще реляційна?**
Документна (MongoDB) — коли дані природно є **вкладеним документом**, що читається й пишеться цілком (відгук із відповідями, товар з атрибутами, подія, лог), схема часто змінюється або різниться між записами, багато простих записів/читань, **немає складних зв'язків і транзакцій**. Реляційна (PostgreSQL) — коли дані **зв'язані** (JOIN-и, FK), потрібні **транзакції ACID**, складні вибірки й агрегати, сувора схема й цілісність (гроші, замовлення, склад). У нас ігри (студії, FK, FTS, VIEW) — в Postgres, відгуки (самодостатній документ без JOIN-ів) — в Mongo.

**2. Що таке `@Document` і `@Id`?**
`@Document("reviews")` — позначає клас як документ колекції `reviews` (аналог `@Entity`/`@Table`; без імені колекція = ім'я класу з малої літери). `@Id` (`org.springframework.data.annotation.Id`) — поле `_id`. Тип `String` — Spring мапить його на `ObjectId`, який генерує **сама Mongo** при першому `save` (як `IDENTITY` у Postgres, але глобально унікальний і без звернення до бази за лічильником). Решта полів стають полями JSON-документа; вкладений клас `Reply` — вкладеним об'єктом.

**3. Що дає `MongoRepository` і як працюють похідні запити?**
`MongoRepository<Review, String>` — готовий CRUD (`save`, `findById`, `findAll`, `deleteById`, `count`…) + пагінація/сортування; реалізацію Spring Data генерує сам (як для JPA). Похідний метод — запит із **назви**: `findByGameIdOrderByCreatedAtDesc(gameId)` → `{gameId: ?0}` + `sort {createdAt: -1}`; `findByRepliesAuthor(a)` → `{"replies.author": ?0}` (вкладене поле через крапку). Складніше — `@Query("{...}")` із JSON-фільтром.

**4. Що таке polyglot persistence і навіщо?**
Одна система використовує **кілька різних сховищ**, кожне під свій тип даних: реляційне — для зв'язаних даних із транзакціями, документне — для відгуків, кеш — для швидких ключів, пошуковий рушій — для пошуку. Плюс: кожному даному — найзручніше сховище. Мінус: більше інфраструктури, **немає транзакцій і FK між сховищами**, складніша консистентність та тестування. У нас: ігри — PostgreSQL, відгуки — MongoDB.

**5. Чому немає FK між Postgres і Mongo і як підтримується цілісність?**
FK — це механізм **однієї** СУБД; Postgres не знає про колекції в іншому сервері. `gameId` у відгуку — лише число («логічне посилання»). Тому цілісність забезпечує **код сервісу**: перед створенням відгуку перевіряємо гру в Postgres (немає — 404), при видаленні гри каскадно видаляємо відгуки (подія `GameDeletedEvent`). Спільної транзакції немає, тож це **eventual consistency**: можливі короткочасні розбіжності (сирітські відгуки), які закривають фонове очищення чи outbox.

**6. Як підключити Mongo: Docker і starter?**
У `docker-compose.yml` — сервіс `mongo:7` (порт 27017, volume для даних), `docker compose up -d`. У `pom.xml` — `spring-boot-starter-data-mongodb` (драйвер + Spring Data MongoDB + автоконфігурація клієнта `MongoClient`/`MongoTemplate`). Адреса — `spring.data.mongodb.uri=mongodb://localhost:27017/games` (база `games` з'являється при першому записі, створювати її не треба). `auto-index-creation=true` створює індекс із `@CompoundIndex` при старті.

**7. Як працює тест із Testcontainers для Mongo?**
`@DataMongoTest` піднімає лише Mongo-«зріз» Spring (без веб-шару й Postgres). Реальну базу дає `static MongoDBContainer("mongo:7")` з `@Container`, а `@ServiceConnection` сам підставляє її адресу в налаштування Spring — ручний `@DynamicPropertySource` не потрібен. Автономність: `@BeforeEach repository.deleteAll()`. Для end-to-end тестів обох баз — спільний `AbstractIntegrationTest`: два singleton-контейнери (Postgres і Mongo), адреси підставляє `@DynamicPropertySource`.
