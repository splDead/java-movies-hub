package ru.practicum.moviehub.api;

import java.util.List;

public class MovieValidationException extends RuntimeException {
    private final List<String> details;

    public MovieValidationException(List<String> details) {
        super("Ошибка валидации");
        this.details = details;
    }

    public List<String> getDetails() {
        return details;
    }
}
