package com.example.app.exception;

/** Відгук не знайдено (або він належить іншій грі) → 404. */
public class ReviewNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ReviewNotFoundException(String id) {
        super("Review with id " + id + " not found");
    }
}
