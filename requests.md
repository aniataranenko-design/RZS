# requests.md — перевірка CRUD для `Game` (відеоігри)

Базова адреса: `http://localhost:8081/api/games`

Після запуску сидер `GameSeeder` додає 5 ігор (id 1–5):
1 — The Witcher 3 (RPG), 2 — S.T.A.L.K.E.R. 2 (Shooter), 3 — Hollow Knight (Metroidvania),
4 — Civilization VI (Strategy), 5 — Elden Ring (RPG).

---

## 1. Перелік — `GET /api/games` → 200

```bash
curl http://localhost:8081/api/games
```

Очікувано: масив **карток** (`id`, `title`, `genre`, `price`, `coverUrl`), без `developer`/`rating`.

```json
[
  { "id": 1, "title": "The Witcher 3: Wild Hunt", "genre": "RPG", "price": 399.00, "coverUrl": "https://example.com/covers/witcher3.jpg" },
  ...
]
```

## 2. Фільтр за жанром — `GET /api/games?genre=...` → 200

```bash
curl "http://localhost:8081/api/games?genre=RPG"
```

Очікувано: 2 ігри (Witcher 3, Elden Ring). Регістр не важливий (`?genre=rpg` теж працює).

## 3. Одна гра — `GET /api/games/{id}` → 200

```bash
curl http://localhost:8081/api/games/1
```

Очікувано: **повний** DTO деталей.

```json
{
  "id": 1, "title": "The Witcher 3: Wild Hunt", "developer": "CD Projekt Red",
  "releaseYear": 2015, "genre": "RPG", "platform": "PC",
  "price": 399.00, "rating": 9.7, "coverUrl": "https://example.com/covers/witcher3.jpg"
}
```

## 4. Неіснуюча гра → 404

```bash
curl -i http://localhost:8081/api/games/999
```

Очікувано: `HTTP/1.1 404` і JSON у єдиному форматі помилок (ПЗ 1.5):

```json
{ "status": 404, "error": "Not Found", "message": "Game with id 999 not found", "details": [] }
```

## 5. Створити — `POST /api/games` → 201

```bash
curl -i -X POST http://localhost:8081/api/games \
  -H "Content-Type: application/json" \
  -d '{ "title": "Hades", "developer": "Supergiant Games", "releaseYear": 2020, "genre": "Roguelike", "platform": "PC", "price": 349.00, "rating": 9.2, "coverUrl": "https://example.com/covers/hades.jpg" }'
```

Очікувано: `HTTP/1.1 201`, у тілі — створена гра з `id: 6` (id призначає сервер).

## 6. Оновити — `PUT /api/games/{id}` → 200

```bash
curl -i -X PUT http://localhost:8081/api/games/1 \
  -H "Content-Type: application/json" \
  -d '{ "title": "The Witcher 3: Wild Hunt — Complete Edition", "developer": "CD Projekt Red", "releaseYear": 2016, "genre": "RPG", "platform": "PC", "price": 499.00, "rating": 9.8, "coverUrl": "https://example.com/covers/witcher3-ce.jpg" }'
```

Очікувано: `HTTP/1.1 200`, оновлені дані з тим самим `id: 1`.

### Оновити неіснуючу → 404

```bash
curl -i -X PUT http://localhost:8081/api/games/999 \
  -H "Content-Type: application/json" \
  -d '{ "title": "Ghost", "developer": "Nobody", "releaseYear": 2020, "genre": "RPG" }'
```

## 7. Видалити — `DELETE /api/games/{id}` → 204

```bash
curl -i -X DELETE http://localhost:8081/api/games/2
```

Очікувано: `HTTP/1.1 204` (без тіла). Повторний запит → `404`:

```bash
curl -i -X DELETE http://localhost:8081/api/games/2
```

## 8. Порушення валідації → 400

Порожня назва, від'ємний рік і рейтинг > 10:

```bash
curl -i -X POST http://localhost:8081/api/games \
  -H "Content-Type: application/json" \
  -d '{ "title": "", "developer": "Test", "releaseYear": -2020, "genre": "RPG", "price": -10, "rating": 15 }'
```

Очікувано: `HTTP/1.1 400 Bad Request` — спрацювали `@NotBlank`, `@Positive`, `@PositiveOrZero`, `@DecimalMax`:

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "details": [
    "price: price не може бути від'ємною",
    "rating: rating має бути від 0 до 10",
    "releaseYear: releaseYear має бути додатним",
    "title: title не може бути порожнім"
  ]
}
```

## 9. Некоректний JSON → 400

```bash
curl -i -X POST http://localhost:8081/api/games \
  -H "Content-Type: application/json" \
  -d '{ not a json'
```

```json
{ "status": 400, "error": "Bad Request", "message": "Malformed JSON request", "details": [] }
```

## 10. id не число → 400

```bash
curl -i http://localhost:8081/api/games/abc
```

```json
{ "status": 400, "error": "Bad Request", "message": "Invalid value 'abc' for parameter 'id'", "details": [] }
```

---

### Підсумок кодів відповіді

| Операція | Успіх | Неіснуючий id | Невалідне тіло |
|---|---|---|---|
| `GET /api/games` | 200 | — | — |
| `GET /api/games/{id}` | 200 | 404 | 400 (id не число) |
| `POST /api/games` | 201 | — | 400 |
| `PUT /api/games/{id}` | 200 | 404 | 400 |
| `DELETE /api/games/{id}` | 204 | 404 | — |
