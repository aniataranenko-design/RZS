package com.example.app.web.error;

import com.example.app.exception.GameNotFoundException;
import com.example.app.exception.ReviewNotFoundException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

/**
 * Глобальна обробка помилок: перетворює винятки на {@link ErrorResponse}
 * з правильним HTTP-статусом. Контролер і сервіс про формат помилок нічого не знають.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Гру не знайдено → 404. */
    @ExceptionHandler(GameNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleNotFound(GameNotFoundException ex) {
        return ErrorResponse.of(404, "Not Found", ex.getMessage());
    }

    /** Відгук не знайдено (ПЗ 2.6, MongoDB) → 404. */
    @ExceptionHandler(ReviewNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleReviewNotFound(ReviewNotFoundException ex) {
        return ErrorResponse.of(404, "Not Found", ex.getMessage());
    }

    /** Порушено правила @Valid на GameRequest → 400 з переліком проблемних полів. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(MethodArgumentNotValidException ex) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .sorted()
                .toList();
        return new ErrorResponse(400, "Bad Request", "Validation failed", details);
    }

    /** Тіло запиту не є коректним JSON (або тип поля не той) → 400. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleUnreadable(HttpMessageNotReadableException ex) {
        return ErrorResponse.of(400, "Bad Request", "Malformed JSON request");
    }

    /** id у шляху не число (напр. /api/games/abc) → 400. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ErrorResponse.of(400, "Bad Request",
                "Invalid value '" + ex.getValue() + "' for parameter '" + ex.getName() + "'");
    }

    /** Обов'язковий параметр запиту відсутній (напр. /api/games/count без ?genre=) → 400. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleMissingParam(MissingServletRequestParameterException ex) {
        return ErrorResponse.of(400, "Bad Request",
                "Required parameter '" + ex.getParameterName() + "' is missing");
    }

    /**
     * Сортування за неіснуючим полем (напр. ?sort=foo) → 400 замість 500.
     * Spring Data кидає PropertyReferenceException; шар доступу до даних може обгорнути
     * його в InvalidDataAccessApiUsageException — обробляємо обидва варіанти.
     */
    @ExceptionHandler({PropertyReferenceException.class, InvalidDataAccessApiUsageException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleBadSort(RuntimeException ex) {
        return ErrorResponse.of(400, "Bad Request", "Invalid sort or query parameter: " + ex.getMessage());
    }
}
