# requests.md — API `Game` (відеоігри) на PostgreSQL

> ПЗ 2.5 додає: повнотекстовий пошук `/search`, поле `developer` у картках (студія — окрема таблиця) і демонстрацію N+1.

Базова адреса: `http://localhost:8081/api/games`

Передумови:

```bash
docker compose up -d          # PostgreSQL 16 у Docker
# далі запустити GameCrudApplication (IDEA ▶ або mvn spring-boot:run)
```

Після першого старту Liquibase створює таблицю `games`, вставляє **30 ігор**, а також VIEW `games_on_sale`
і функцію `count_games_by_genre`. Приклади нижче розраховані на чисту базу (`docker compose down -v`, потім `up -d`).

> У PowerShell пиши `curl.exe` замість `curl` і бери URL з `?` та `&` у лапки.

---

## Модуль 2: пагінація і сортування — `GET /api/games/page`

Параметри (Spring сам збирає з них `Pageable`):

| Параметр | Значення | Типово |
|---|---|---|
| `page` | номер сторінки, **з 0** | `0` |
| `size` | розмір сторінки (максимум 100) | `10` |
| `sort` | `поле,asc` або `поле,desc`; можна кілька `sort` | `id,asc` |
| `genre` | фільтр за жанром (без урахування регістру) | — |

### Сторінка 0

```bash
curl "http://localhost:8081/api/games/page?page=0&size=5"
```

```json
{
  "content": [
    { "id": 1, "title": "The Witcher 3: Wild Hunt", "developer": "CD Projekt Red", "genre": "RPG", "price": 399.00, "coverUrl": "https://example.com/covers/the-witcher-3-wild-hunt.jpg" },
    { "id": 2, "title": "S.T.A.L.K.E.R. 2: Heart of Chornobyl", "developer": "GSC Game World", "genre": "Shooter", "price": 1299.00, "coverUrl": "..." },
    { "id": 3, "title": "Hollow Knight", "developer": "Team Cherry", "genre": "Metroidvania", "price": 259.00, "coverUrl": "..." },
    { "id": 4, "title": "Civilization VI", "developer": "Firaxis Games", "genre": "Strategy", "price": 599.00, "coverUrl": "..." },
    { "id": 5, "title": "Elden Ring", "developer": "FromSoftware", "genre": "RPG", "price": 1499.00, "coverUrl": "..." }
  ],
  "page": 0,
  "size": 5,
  "totalElements": 30,
  "totalPages": 6
}
```

### Сторінка 1 (інші записи — 6…10)

```bash
curl "http://localhost:8081/api/games/page?page=1&size=5"
```

```json
{
  "content": [
    { "id": 6,  "title": "Hades", "developer": "Supergiant Games", "genre": "Roguelike", "price": 349.00, "coverUrl": "..." },
    { "id": 7,  "title": "Cyberpunk 2077", "developer": "CD Projekt Red", "genre": "RPG", "price": 899.00, "coverUrl": "..." },
    { "id": 8,  "title": "Baldur's Gate 3", "developer": "Larian Studios", "genre": "RPG", "price": 1199.00, "coverUrl": "..." },
    { "id": 9,  "title": "Metro Exodus", "developer": "4A Games", "genre": "Shooter", "price": 499.00, "coverUrl": "..." },
    { "id": 10, "title": "DOOM Eternal", "developer": "id Software", "genre": "Shooter", "price": 599.00, "coverUrl": "..." }
  ],
  "page": 1,
  "size": 5,
  "totalElements": 30,
  "totalPages": 6
}
```

### Сортування

```bash
# найдорожчі спочатку
curl "http://localhost:8081/api/games/page?size=3&sort=price,desc"
# → дві гри по 1999 (EA Sports FC 25, The Legend of Zelda: TotK), потім God of War Ragnarok (1899)

# за рейтингом, а при однаковому — за назвою
curl "http://localhost:8081/api/games/page?size=5&sort=rating,desc&sort=title,asc"
```

### Фільтр + пагінація + сортування разом

```bash
curl "http://localhost:8081/api/games/page?genre=rpg&size=2&sort=rating,desc"
```

```json
{
  "content": [
    { "id": 8, "title": "Baldur's Gate 3", "developer": "Larian Studios", "genre": "RPG", "price": 1199.00, "coverUrl": "..." },
    { "id": 1, "title": "The Witcher 3: Wild Hunt", "developer": "CD Projekt Red", "genre": "RPG", "price": 399.00, "coverUrl": "..." }
  ],
  "page": 0, "size": 2, "totalElements": 5, "totalPages": 3
}
```

### Сортування за неіснуючим полем → 400

```bash
curl -i "http://localhost:8081/api/games/page?sort=foo,asc"
```

```json
{ "status": 400, "error": "Bad Request", "message": "Invalid sort or query parameter: No property 'foo' found for type 'Game'...", "details": [] }
```

(Точний текст `message` формує Spring Data, головне — статус 400 і єдиний формат помилки.)

---

## ПЗ 2.5: повнотекстовий пошук — `GET /api/games/search?q=`

Шукає **за словами** (а не за підрядком) у назві, студії, жанрі й платформі. Під капотом —
`tsvector` + GIN-індекс + нативний запит `search_vector @@ plainto_tsquery('simple', :q)`,
результати відсортовано за `ts_rank` (слово в назві важить більше, ніж у студії чи жанрі).

### Одне слово

```bash
curl "http://localhost:8081/api/games/search?q=knight"
```

```json
[
    { "id": 3, "title": "Hollow Knight", "developer": "Team Cherry", "genre": "Metroidvania", "price": 259.00, "coverUrl": "..." },
    { "id": 24, "title": "Hollow Knight: Silksong", "developer": "Team Cherry", "genre": "Metroidvania", "price": 449.00, "coverUrl": "..." }
]
```

### Кілька слів звужують результат (логічне «І»)

```bash
curl "http://localhost:8081/api/games/search?q=rpg"          # → 5 ігор (слово «RPG» є у жанрі)
curl "http://localhost:8081/api/games/search?q=rpg%20projekt" # → лише 2: «RPG» І «Projekt» (студія CD Projekt Red)
```

```json
[
    { "id": 1, "title": "The Witcher 3: Wild Hunt", "developer": "CD Projekt Red", "genre": "RPG", "price": 399.00, "coverUrl": "..." },
    { "id": 7, "title": "Cyberpunk 2077", "developer": "CD Projekt Red", "genre": "RPG", "price": 899.00, "coverUrl": "..." }
]
```

### Підрядок — це не слово

```bash
curl "http://localhost:8081/api/games/search?q=kni"      # → []   («kni» — не слово; LIKE '%kni%' знайшов би Knight)
curl "http://localhost:8081/api/games/search?q=%20%20"   # → []   (порожній запит; до БД не йдемо)
curl -i "http://localhost:8081/api/games/search"         # → 400  (немає обов'язкового параметра q)
```

### Те саме напряму в БД (можна показати викладачу)

```bash
docker exec -it games-postgres psql -U games -d games -c \
  "SELECT id, title, search_vector FROM games WHERE id IN (1, 3);"

docker exec -it games-postgres psql -U games -d games -c \
  "SELECT title, ts_rank(search_vector, plainto_tsquery('simple','knight')) AS rank
     FROM games WHERE search_vector @@ plainto_tsquery('simple','knight') ORDER BY rank DESC;"
```

---

## Модуль 2 (оглядово): VIEW і збережена функція

### Ігри зі знижкою — SQL-подання `games_on_sale` (ціна < 500)

```bash
curl http://localhost:8081/api/games/on-sale
```

Повертає 14 ігор, від найдешевшої: `Counter-Strike 2` (0.00), `Stardew Valley` (229.00), далі `Hollow Knight` і `Balatro` (по 259.00) …

### Кількість ігор жанру — функція `count_games_by_genre`

```bash
curl "http://localhost:8081/api/games/count?genre=RPG"
# → 5

curl -i "http://localhost:8081/api/games/count"
# → 400 { "status": 400, "message": "Required parameter 'genre' is missing", ... }
```

### Те саме напряму в БД

```bash
docker exec -it games-postgres psql -U games -d games -c "SELECT * FROM games_on_sale LIMIT 3;"
docker exec -it games-postgres psql -U games -d games -c "SELECT count_games_by_genre('RPG');"
docker exec -it games-postgres psql -U games -d games -c "SELECT id, author, filename FROM databasechangelog;"
```

---

## CRUD (контракт з Модуля 1 не змінився)

```bash
# перелік без пагінації (+ старий фільтр)
curl http://localhost:8081/api/games
curl "http://localhost:8081/api/games?genre=RPG"

# одна гра → 200 / 404
curl http://localhost:8081/api/games/1
curl -i http://localhost:8081/api/games/999

# створити → 201 (id видає PostgreSQL)
curl -i -X POST http://localhost:8081/api/games \
  -H "Content-Type: application/json" \
  -d '{ "title": "Hades II", "developer": "Supergiant Games", "releaseYear": 2025, "genre": "Roguelike", "platform": "PC", "price": 549.00, "rating": 9.0 }'

# оновити → 200 / 404
curl -i -X PUT http://localhost:8081/api/games/1 \
  -H "Content-Type: application/json" \
  -d '{ "title": "The Witcher 3: Complete Edition", "developer": "CD Projekt Red", "releaseYear": 2016, "genre": "RPG", "platform": "PC", "price": 499.00, "rating": 9.8 }'

# видалити → 204 / 404
curl -i -X DELETE http://localhost:8081/api/games/2

# невалідне тіло → 400 з details
curl -i -X POST http://localhost:8081/api/games \
  -H "Content-Type: application/json" \
  -d '{ "title": "", "developer": "Test", "releaseYear": -2020, "genre": "RPG", "price": -10, "rating": 15 }'
```

Після перезапуску застосунку створені/змінені дані **зберігаються** — тепер вони в PostgreSQL, а не в пам'яті.

---

### Підсумок кодів відповіді

| Операція | Успіх | Помилки |
|---|---|---|
| `GET /api/games` | 200 | — |
| `GET /api/games/page` | 200 | 400 (невідоме поле сортування) |
| `GET /api/games/search?q=` | 200 (порожній запит → `[]`) | 400 (немає `q`) |
| `GET /api/games/{id}` | 200 | 404, 400 (id не число) |
| `POST /api/games` | 201 | 400 |
| `PUT /api/games/{id}` | 200 | 404, 400 |
| `DELETE /api/games/{id}` | 204 | 404 |
| `GET /api/games/on-sale` | 200 | — |
| `GET /api/games/count?genre=` | 200 | 400 (немає genre) |
