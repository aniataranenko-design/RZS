package com.example.app.web;

import com.example.app.service.GameService;
import com.example.app.web.dto.GameCardDto;
import com.example.app.web.dto.GameDetailDto;
import com.example.app.web.dto.GameRequest;
import com.example.app.web.dto.PageDto;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/games")
public class GameController {

    private final GameService service;

    public GameController(GameService service) {
        this.service = service;
    }

    /** GET /api/games  або  GET /api/games?genre=RPG */
    @GetMapping
    public List<GameCardDto> findAll(@RequestParam(required = false) String genre) {
        return service.findAll(genre);
    }

    /**
     * Модуль 2: ПАГІНОВАНИЙ і СОРТОВАНИЙ перелік.
     * Spring сам збирає {@link Pageable} з параметрів запиту:
     * <pre>
     *   ?page=1            — номер сторінки (з 0)
     *   ?size=5            — розмір сторінки
     *   ?sort=price,desc   — сортування (можна кілька: &amp;sort=title,asc)
     * </pre>
     * Без параметрів — сторінка 0, 10 записів, сортування за id.
     * Приклад: GET /api/games/page?genre=RPG&amp;page=0&amp;size=5&amp;sort=rating,desc
     */
    @GetMapping("/page")
    public PageDto<GameCardDto> page(@RequestParam(required = false) String genre,
                                     @PageableDefault(size = 10, sort = "id") Pageable pageable) {
        return service.findPage(genre, pageable);
    }

    /**
     * ПЗ 2.5: ПОВНОТЕКСТОВИЙ пошук. GET /api/games/search?q=dark souls
     * Шукає за СЛОВАМИ (а не підрядком) у назві, студії, жанрі й платформі; кілька слів звужують
     * результат; найрелевантніші — першими. Оголошено ПЕРЕД {@code /{id}}: сталий сегмент
     * має йти раніше за змінний.
     */
    @GetMapping("/search")
    public List<GameCardDto> search(@RequestParam String q) {
        return service.search(q);
    }

    /** Модуль 2 (оглядово): ігри зі знижкою — читання SQL-подання (VIEW) games_on_sale. */
    @GetMapping("/on-sale")
    public List<GameCardDto> onSale() {
        return service.findOnSale();
    }

    /** Модуль 2 (оглядово): кількість ігор жанру — збережена функція count_games_by_genre. */
    @GetMapping("/count")
    public long countByGenre(@RequestParam String genre) {
        return service.countByGenre(genre);
    }

    /** GET /api/games/{id} → 200 або 404 */
    @GetMapping("/{id}")
    public GameDetailDto findById(@PathVariable Long id) {
        return service.findById(id);
    }

    /** POST /api/games → 201 Created */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameDetailDto create(@Valid @RequestBody GameRequest request) {
        return service.create(request);
    }

    /** PUT /api/games/{id} → 200 або 404 */
    @PutMapping("/{id}")
    public GameDetailDto update(@PathVariable Long id, @Valid @RequestBody GameRequest request) {
        return service.update(id, request);
    }

    /** DELETE /api/games/{id} → 204 No Content або 404 */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
