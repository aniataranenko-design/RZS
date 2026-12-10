package com.example.app.service;

import com.example.app.web.dto.GameCardDto;
import com.example.app.web.dto.GameDetailDto;
import com.example.app.web.dto.GameRequest;
import com.example.app.web.dto.PageDto;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface GameService {

    /** @param genre необов'язковий фільтр (null або порожній — усі ігри). */
    List<GameCardDto> findAll(String genre);

    GameDetailDto findById(Long id);

    GameDetailDto create(GameRequest request);

    GameDetailDto update(Long id, GameRequest request);

    void delete(Long id);

    // ---------------- Модуль 2 ----------------

    /** Одна сторінка карток + метадані; фільтр за жанром опційний. */
    PageDto<GameCardDto> findPage(String genre, Pageable pageable);

    /**
     * Повнотекстовий пошук за словами, за спаданням релевантності.
     * Порожній запит → порожній результат (до БД не йдемо).
     */
    List<GameCardDto> search(String q);

    /** Ігри зі знижкою — читання SQL-подання games_on_sale. */
    List<GameCardDto> findOnSale();

    /** Кількість ігор жанру, порахована збереженою функцією в БД. */
    long countByGenre(String genre);
}
