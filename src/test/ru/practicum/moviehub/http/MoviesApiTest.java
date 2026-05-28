package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Year;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MoviesApiTest {
    private static final String CT_JSON = "application/json; charset=UTF-8";
    private static final Gson gson = new Gson();
    private static final String BASE = "http://localhost:8080"; // !!! добавьте базовую часть URL
    private static MoviesServer server;
    private static HttpClient client;
    private static MoviesStore store;
    private static HttpResponse.BodyHandler<String> responseBodyHandler;

    @BeforeAll
    static void beforeAll() {
        store = new MoviesStore();
        server = new MoviesServer(store, 8080);
        server.start();

        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        responseBodyHandler = HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
    }

    @BeforeEach
    void beforeEach() {
        store.clearStore();
    }

    @AfterAll
    static void afterAll() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        // создайте объект GET-запроса на эндпоинт /movies
        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .build();

        // Отправьте запрос
        HttpResponse<String> resp = client.send(req, responseBodyHandler);

        // Допишите проверку кода ответа
        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        // Допишите проверку заголовка Content-Type
        String contentTypeHeaderValue = resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        // проверка, что был возвращён массив
        String body = resp.body().trim();
        assertTrue(body.startsWith("[") && body.endsWith("]"), "Ожидается JSON-массив");
    }

    @Test
    void getMovies_whenNotEmpty_returnsMoviesArray() throws Exception {
        Movie movie1 = new Movie("Первый фильм", 2000);
        Movie movie2 = new Movie("Второй фильм", 2001);

        store.addMovie(movie1);
        store.addMovie(movie2);

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);

        String body = resp.body().trim();
        List<Movie> movies = gson.fromJson(body, new ListOfMoviesTypeToken().getType());

        assertEquals(2, movies.size(), "Ожидается список из 2 фильмов");
    }

    @Test
    void getMovie_ById() throws Exception {
        Movie movie = new Movie("Фильм", 2026);
        store.addMovie(movie);

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies/1"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);

        String body = resp.body().trim();
        Movie foundMovie = gson.fromJson(body, Movie.class);

        assertEquals(1, foundMovie.getId(), "ID должен совпадать");
        assertEquals("Фильм", foundMovie.getTitle(), "Название должно совпадать");
        assertEquals(2026, foundMovie.getYear(), "Год должен совпадать");
    }

    @Test
    void getMovie_ByInvalidId() throws Exception {
        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies/100"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(404, resp.statusCode());
        assertEquals("Ошибка", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Фильм с id 100 не найден", errorResponse.getDetails().getFirst());
    }

    @Test
    void getMovie_ByIncorrectId() throws Exception {
        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies/avatar"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(400, resp.statusCode());
        assertEquals("Ошибка", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Идентификатор фильма должен быть числом", errorResponse.getDetails().getFirst());
    }

    @Test
    void getMovie_ByCorrectYear() throws Exception {
        Movie movie = new Movie("Фильм для фильтра по году", 2020);
        store.addMovie(movie);

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies/?year=2020"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        List<Movie> movies = gson.fromJson(body, new ListOfMoviesTypeToken().getType());

        assertEquals(200, resp.statusCode());
        assertEquals(1, movies.size());
        assertEquals("Фильм для фильтра по году", movies.getFirst().getTitle());
        assertEquals(2020, movies.getFirst().getYear());
    }

    @Test
    void getMovie_ByIncorrectYear() throws Exception {
        Movie movie = new Movie("Фильм для фильтра по году", 2020);
        store.addMovie(movie);

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies/?year=2018"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        List<Movie> movies = gson.fromJson(body, new ListOfMoviesTypeToken().getType());

        assertEquals(200, resp.statusCode());
        assertEquals(0, movies.size());
    }

    @Test
    void getMovie_ByInvalidYear() throws Exception {
        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies/?year=abc"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(400, resp.statusCode());
        assertEquals("Ошибка", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Параметр year должен быть числом", errorResponse.getDetails().getFirst());
    }

    @Test
    void getMovie_ByInvalidParameter() throws Exception {
        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies/?country=RU"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(400, resp.statusCode());
        assertEquals("Ошибка", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Поддерживается только фильтрация по параметру year", errorResponse.getDetails().getFirst());
    }

    @Test
    void postMovies_addCorrectMovie() throws Exception {
        String jsonBody = "{\"title\":\"Отличное кино\",\"year\":1999}";

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);

        assertEquals(201, resp.statusCode(), "POST /movies должен возвращать статус 201 при успешном создании");

        String body = resp.body().trim();
        Movie createdMovie = gson.fromJson(body, Movie.class);

        assertEquals(1, createdMovie.getId(), "ID должен быть 1, первое успешное добавление");
        assertEquals("Отличное кино", createdMovie.getTitle(), "Названия должны совпадать");
        assertEquals(1999, createdMovie.getYear(), "Год должен совпадать");
    }

    @Test
    void postMovies_addCorrectMovie1888Year() throws Exception {
        String jsonBody = "{\"title\":\"Отличное кино\",\"year\":1888}";

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);

        String body = resp.body().trim();
        Movie createdMovie = gson.fromJson(body, Movie.class);

        assertEquals(1888, createdMovie.getYear(), "Год должен совпадать");
    }

    @Test
    void postMovies_addCorrectMovieYearAfterCurrent() throws Exception {
        int currentYear = Year.now().getValue();
        String jsonBody = String.format("{\"title\":\"Фильм будущего года\",\"year\":%d}", currentYear + 1);

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);

        String body = resp.body().trim();
        Movie createdMovie = gson.fromJson(body, Movie.class);

        assertEquals(currentYear + 1, createdMovie.getYear(), "Год должен совпадать");
    }

    @Test
    void postMovies_addMovieWithoutTitle() throws Exception {
        String jsonBody = "{\"year\":1999}";

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(422, resp.statusCode());
        assertEquals("Ошибка валидации", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Название фильма не может быть пустым или null", errorResponse.getDetails().getFirst());
    }

    @Test
    void postMovies_addMovieEmptyBody() throws Exception {
        String jsonBody = "";

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(400, resp.statusCode());
        assertEquals("Ошибка", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Тело запроса не может быть пустым", errorResponse.getDetails().getFirst());
    }

    @Test
    void postMovies_addMovieWithInvalidJson() throws Exception {
        String jsonBody = "{\"title\":\"Начало\", \"year\":2010";

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(400, resp.statusCode());
        assertEquals("Ошибка", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Некорректный формат JSON. Проверьте синтаксис запроса.", errorResponse.getDetails().getFirst());
    }

    @Test
    void postMovies_addMovieWithLowYear() throws Exception {
        String jsonBody = "{\"title\":\"Фильм будущего\",\"year\":1800}";

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);
        int currentYear = Year.now().getValue();

        assertEquals(422, resp.statusCode());
        assertEquals("Ошибка валидации", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Год выпуска должен быть от 1888 до " + (currentYear + 1), errorResponse.getDetails().getFirst());
    }

    @Test
    void postMovies_addMovieWithHighYear() throws Exception {
        int currentYear = Year.now().getValue();
        String jsonBody = String.format("{\"title\":\"Фильм будущего\",\"year\":%d}", currentYear + 1000);

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(422, resp.statusCode());
        assertEquals("Ошибка валидации", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Год выпуска должен быть от 1888 до " + (currentYear + 1), errorResponse.getDetails().getFirst());
    }

    @Test
    void postMovies_addMovieWithLongTitleAndInvalidYear() throws Exception {
        String jsonBody = "{\"title\":\"Хроники сломанного квантового ускорителя и бесконечные блуждания забытых инженеров в параллельных мирах темной материи\",\"year\":5000}";

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(422, resp.statusCode());
        assertEquals("Ошибка валидации", errorResponse.getError());
        assertEquals(2, errorResponse.getDetails().size());
        assertEquals("Название фильма не может быть длиннее 100 символов", errorResponse.getDetails().getFirst());
        assertEquals("Год выпуска должен быть от 1888 до 2027", errorResponse.getDetails().getLast());
    }

    @Test
    void deleteMovie_ByCorrectId() throws Exception {
        Movie movie = new Movie("Фильм", 2026);
        store.addMovie(movie);

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies/1"))
                .DELETE()
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);

        assertEquals(204, resp.statusCode());
        assertTrue(store.getStore().get(2026).isEmpty());
    }

    @Test
    void deleteMovie_ByIncorrectId() throws Exception {
        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies/13"))
                .DELETE()
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(404, resp.statusCode());
        assertTrue(store.getStore().isEmpty());
        assertEquals("Ошибка", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Фильм с id 13 не найден", errorResponse.getDetails().getFirst());
    }

    @Test
    void putMovie() throws Exception {
        String jsonBody = "{\"title\":\"Хроники сломанного квантового ускорителя и бесконечные блуждания забытых инженеров в параллельных мирах темной материи\",\"year\":5000}";

        HttpRequest req = HttpRequest
                .newBuilder()
                .uri(URI.create(BASE + "/movies/13"))
                .PUT(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp = client.send(req, responseBodyHandler);
        String body = resp.body().trim();
        ErrorResponse errorResponse = gson.fromJson(body, ErrorResponse.class);

        assertEquals(405, resp.statusCode());
        assertEquals("Ошибка", errorResponse.getError());
        assertEquals(1, errorResponse.getDetails().size());
        assertEquals("Неподдерживаемый HTTP-метод", errorResponse.getDetails().getFirst());
    }
}