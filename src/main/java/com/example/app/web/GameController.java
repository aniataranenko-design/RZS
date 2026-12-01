package com.example.app.web;

import com.example.app.service.GameService;
import com.example.app.web.dto.GameCardDto;
import com.example.app.web.dto.GameDetailDto;
import com.example.app.web.dto.GameRequest;
import jakarta.validation.Valid;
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
