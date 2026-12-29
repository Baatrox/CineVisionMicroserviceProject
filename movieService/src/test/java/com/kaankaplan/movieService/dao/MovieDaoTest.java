package com.kaankaplan.movieService.dao;

import com.kaankaplan.movieService.entity.Category;
import com.kaankaplan.movieService.entity.Director;
import com.kaankaplan.movieService.entity.Movie;
import com.kaankaplan.movieService.entity.MovieImage;
import com.kaankaplan.movieService.entity.dto.MovieResponseDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Checks which movies the site shows, with an in-memory database. */
@DataJpaTest(properties = {
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
class MovieDaoTest {

    @Autowired
    private MovieDao movieDao;

    @Autowired
    private TestEntityManager database;

    private Category category;
    private Director director;

    @BeforeEach
    void setUp() {
        category = new Category();
        category.setCategoryName("Fantasy");
        database.persist(category);
        director = Director.builder().directorName("Colin Levy").build();
        database.persist(director);

        saveMovie("In cinemas", true, -30);
        saveMovie("Coming soon", false, 30);
    }

    @Test
    void showsOnlyReleasedMoviesAsInCinemas() {
        assertThat(names(movieDao.getAllDisplayingMoviesInVision())).containsExactly("In cinemas");
    }

    @Test
    void showsOnlyFutureMoviesAsComingSoon() {
        assertThat(names(movieDao.getAllComingSoonMovies())).containsExactly("Coming soon");
    }

    private void saveMovie(String name, boolean display, int daysFromNow) {
        Movie movie = Movie.builder()
                .movieName(name)
                .isDisplay(display)
                .releaseDate(new Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(daysFromNow)))
                .category(category)
                .director(director)
                .build();
        database.persist(movie);

        // The site only shows movies that have an image
        MovieImage image = new MovieImage();
        image.setImageUrl("/posters/test.svg");
        image.setMovie(movie);
        database.persistAndFlush(image);
    }

    private List<String> names(List<MovieResponseDto> movies) {
        return movies.stream().map(MovieResponseDto::getMovieName).collect(java.util.stream.Collectors.toList());
    }
}
