package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.api.MovieValidationException;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class MoviesHandler extends BaseHttpHandler {
    private final MoviesStore store;
    private final Gson gson;

    public MoviesHandler(MoviesStore store, Gson gson) {
        this.store = store;
        this.gson = gson;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        ErrorResponse errorResponse;

        switch (method) {
            case "GET":
                if (!path.equals("/movies") && !path.equals("/movies/")) {
                    handleGetMovieById(exchange, path);
                } else {
                    handleGetMovie(exchange);
                }
                break;
            case "POST":
                String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
                if (contentType == null || !contentType.toLowerCase().contains("application/json")) {
                    errorResponse = new ErrorResponse("Неправильно значение заголовка", List.of("Ожидается Content-Type: application/json"));
                    sendJson(exchange, 415, gson.toJson(errorResponse));
                } else {
                    handlePostMovie(exchange);
                }
                break;
            case "DELETE":
                handleDeleteMovie(exchange, path);
                break;
            default:
                errorResponse = new ErrorResponse("Ошибка", List.of("Неподдерживаемый HTTP-метод"));
                sendJson(exchange, 405, gson.toJson(errorResponse));
        }
    }

    private void handleDeleteMovie(HttpExchange exchange, String path) throws IOException {
        int movieIdToDelete = parseAndValidateId(exchange, path);
        if (movieIdToDelete == -1) {
            return;
        }

        boolean isDeleted = store.deleteMovie(movieIdToDelete);
        if (isDeleted) {
            sendNoContent(exchange);
        } else {
            ErrorResponse errorResponse = new ErrorResponse("Ошибка", List.of("Фильм с id " + movieIdToDelete + " не найден"));
            sendJson(exchange, 404, gson.toJson(errorResponse));
        }
    }

    private void handlePostMovie(HttpExchange exchange) throws IOException {
        ErrorResponse errorResponse;

        try {
            String body = readRequestBody(exchange);
            Movie movie = gson.fromJson(body, Movie.class);

            if (movie == null) {
                errorResponse = new ErrorResponse("Ошибка", List.of("Тело запроса не может быть пустым"));
                sendJson(exchange, 400, gson.toJson(errorResponse));
                return;
            }

            movie.validate();

            store.addMovie(movie);

            sendJson(exchange, 201, gson.toJson(movie));
        } catch (JsonSyntaxException e) {
            errorResponse = new ErrorResponse("Ошибка", List.of("Некорректный формат JSON. Проверьте синтаксис запроса."));
            sendJson(exchange, 400, gson.toJson(errorResponse));
        } catch (MovieValidationException e) {
            errorResponse = new ErrorResponse("Ошибка валидации", e.getDetails());
            sendJson(exchange, 422, gson.toJson(errorResponse));
        } catch (Exception e) {
            errorResponse = new ErrorResponse("Ошибка", List.of("Некорректный формат запроса"));
            sendJson(exchange, 400, gson.toJson(errorResponse));
        }
    }

    private void handleGetMovie(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getQuery();
        List<Movie> allMovies = store.getStore().values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toList());

        if (query == null || query.isEmpty()) {
            sendJson(exchange, 200, gson.toJson(allMovies));
        } else {
            handleFilteredMovieByYear(exchange, query, allMovies);
        }
    }

    private void handleGetMovieById(HttpExchange exchange, String path) throws IOException {
        ErrorResponse errorResponse;

        int movieId = parseAndValidateId(exchange, path);

        if (movieId == -1) {
            return;
        }

        Optional<Movie> foundMovie = findMovieById(movieId);

        if (foundMovie.isPresent()) {
            Movie movie = foundMovie.get();
            movie.validate();
            sendJson(exchange, 200, gson.toJson(movie));
        } else {
            errorResponse = new ErrorResponse("Ошибка", List.of("Фильм с id " + movieId + " не найден"));
            sendJson(exchange, 404, gson.toJson(errorResponse));
        }
    }

    private Optional<Movie> findMovieById(int id) {
        return store.getStore().values().stream()
                .flatMap(List::stream)
                .filter(movie -> movie.getId() == id)
                .findFirst();
    }

    private int parseAndValidateId(HttpExchange exchange, String path) throws IOException {
        String[] pathParts = path.split("/");
        ErrorResponse errorResponse;

        if (pathParts.length != 3 || !pathParts[1].equals("movies")) {
            errorResponse = new ErrorResponse("Ошибка", List.of("Некорректный путь запроса"));
            sendJson(exchange, 400, gson.toJson(errorResponse));
            return -1;
        }

        try {
            int movieId = Integer.parseInt(pathParts[2]);

            if (movieId <= 0) {
                errorResponse = new ErrorResponse("Ошибка", List.of("Идентификатор фильма должен быть больше 0"));
                sendJson(exchange, 400, gson.toJson(errorResponse));
                return -1;
            }

            return movieId;
        } catch (NumberFormatException e) {
            errorResponse = new ErrorResponse("Ошибка", List.of("Идентификатор фильма должен быть числом"));
            sendJson(exchange, 400, gson.toJson(errorResponse));
            return -1;
        }
    }

    private void handleFilteredMovieByYear(HttpExchange exchange, String query, List<Movie> allMovies) throws IOException {
        ErrorResponse errorResponse;

        if (!query.startsWith("year=")) {
            errorResponse = new ErrorResponse("Ошибка", List.of("Поддерживается только фильтрация по параметру year"));
            sendJson(exchange, 400, gson.toJson(errorResponse));
            return;
        }

        try {
            String yearString = query.substring("year=".length());
            int targetYear = Integer.parseInt(yearString);

            List<Movie> filteredMovies = allMovies.stream()
                    .filter(movie -> movie.getYear() == targetYear)
                    .collect(Collectors.toList());

            sendJson(exchange, 200, gson.toJson(filteredMovies));
        } catch (NumberFormatException e) {
            errorResponse = new ErrorResponse("Ошибка", List.of("Параметр year должен быть числом"));
            sendJson(exchange, 400, gson.toJson(errorResponse));
        }
    }
}
