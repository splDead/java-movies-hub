package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public class MoviesStore {
    private final HashMap<Integer, List<Movie>> store;
    private final AtomicInteger idGenerator = new AtomicInteger(1);

    public MoviesStore() {
        this.store = new HashMap<>();
    }

    public HashMap<Integer, List<Movie>> getStore() {
        return store;
    }

    public void addMovie(Movie movie) {
        int newId = idGenerator.getAndIncrement();
        int year = movie.getYear();
        List<Movie> set;

        movie.setId(newId);

        if (store.containsKey(year)) {
            set = store.get(year);
        } else {
            set = new ArrayList<>();
        }

        set.add(movie);
        store.put(year, set);
    }

    public boolean deleteMovie(int movieId) {
        boolean removed = false;

        for (List<Movie> moviesList : store.values()) {
            if (moviesList != null) {
                if (moviesList.removeIf(movie -> movie.getId() == movieId)) {
                    removed = true;
                    break;
                }
            }
        }

        return removed;
    }

    public void clearStore() {
        store.clear();
        idGenerator.set(1);
    }
}