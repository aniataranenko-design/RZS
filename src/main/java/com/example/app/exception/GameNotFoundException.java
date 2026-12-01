package com.example.app.exception;

/**
 * Кидається, коли гру з указаним id не знайдено.
 * Статус 404 і тіло відповіді тепер формує {@link com.example.app.web.error.GlobalExceptionHandler}.
 */
public class GameNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public GameNotFoundException(Long id) {
        super("Game with id " + id + " not found");
    }
}
