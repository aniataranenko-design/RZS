package com.example.app.event;

/**
 * Подія «гру видалено з PostgreSQL». Дає змогу почистити пов'язані дані в ІНШИХ сховищах
 * (відгуки в MongoDB), не пов'язуючи {@code GameService} із Mongo напряму.
 */
public record GameDeletedEvent(Long gameId) {
}
