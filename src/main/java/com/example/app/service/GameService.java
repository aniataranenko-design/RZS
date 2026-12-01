package com.example.app.service;

import com.example.app.web.dto.GameCardDto;
import com.example.app.web.dto.GameDetailDto;
import com.example.app.web.dto.GameRequest;

import java.util.List;

public interface GameService {

    /** @param genre необов'язковий фільтр (null або порожній — усі ігри). */
    List<GameCardDto> findAll(String genre);

    GameDetailDto findById(Long id);

    GameDetailDto create(GameRequest request);

    GameDetailDto update(Long id, GameRequest request);

    void delete(Long id);
}
