package com.kaankaplan.movieService.controller;

import com.kaankaplan.movieService.business.abstracts.MovieService;
import com.kaankaplan.movieService.entity.dto.MovieResponseDto;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks the address and the answer that the website depends on. */
class MovieControllerTest {

    @Test
    void returnsTheMoviesInCinemasAsJson() throws Exception {
        MovieService movieService = mock(MovieService.class);
        when(movieService.getAllDisplayingMoviesInVision()).thenReturn(Collections.singletonList(
                MovieResponseDto.builder().movieId(1).movieName("Sintel").build()));
        MockMvc api = MockMvcBuilders.standaloneSetup(new MovieController(movieService)).build();

        api.perform(get("/api/movie/movies/displayingMovies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].movieId").value(1))
                .andExpect(jsonPath("$[0].movieName").value("Sintel"));
    }
}
