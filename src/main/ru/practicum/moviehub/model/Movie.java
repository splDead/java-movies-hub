package ru.practicum.moviehub.model;

import ru.practicum.moviehub.api.MovieValidationException;

import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Movie {
    private int id;
    private final String title;
    private final int year;

    public Movie(String title, int year) {
        this.title = title;
        this.year = year;
        validate();
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public int getYear() {
        return year;
    }

    public void validate() {
        List<String> errors = new ArrayList<>();

        if (title == null || title.trim().isEmpty()) {
            errors.add("Название фильма не может быть пустым или null");
        } else if (title.length() > 100) {
            errors.add("Название фильма не может быть длиннее 100 символов");
        }

        int currentYear = Year.now().getValue();
        if (year < 1888 || year > (currentYear + 1)) {
            errors.add("Год выпуска должен быть от 1888 до " + (currentYear + 1));
        }

        if (!errors.isEmpty()) {
            throw new MovieValidationException(errors);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Movie movie = (Movie) o;
        return getYear() == movie.getYear() && Objects.equals(getTitle(), movie.getTitle());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getTitle(), getYear());
    }
}