package com.restaurantqr.common.exception;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(GlobalExceptionHandlerTest.FailingController.class)
@Import({GlobalExceptionHandlerTest.FailingController.class, GlobalExceptionHandlerTest.OpenSecurity.class})
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void reportsEachInvalidField() throws Exception {
        mvc.perform(post("/test/items").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.path").value("/test/items"))
                .andExpect(jsonPath("$.requestId").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isString())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"));
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        mvc.perform(post("/test/items").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void rejectsPathVariableOfWrongType() throws Exception {
        mvc.perform(get("/test/items/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void mapsMissingResourceTo404() throws Exception {
        mvc.perform(get("/test/items/1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Menu item not found"));
    }

    @Test
    void mapsConflictTo409WithItsOwnCode() throws Exception {
        mvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_TABLE"));
    }

    @Test
    void unknownUrlUsesSameFormat() throws Exception {
        mvc.perform(get("/no-such-url"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void wrongMethodReturns405() throws Exception {
        mvc.perform(post("/test/conflict"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", "GET"))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void unexpectedErrorDoesNotLeakDetails() throws Exception {
        mvc.perform(get("/test/crash"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("secret-detail"))));
    }

    @Test
    void aLostConnectionIsNotReportedAsAServerError() throws Exception {
        mvc.perform(get("/test/disconnect")).andExpect(content().string(""));
    }

    /** Security has its own tests; here every request must reach the controller. */
    @TestConfiguration
    static class OpenSecurity {

        @Bean
        SecurityFilterChain openFilterChain(HttpSecurity http) {
            return http.csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                    .build();
        }
    }

    @RestController
    static class FailingController {

        record ItemRequest(@NotBlank String name) {
        }

        @PostMapping("/test/items")
        void create(@Valid @RequestBody ItemRequest request) {
        }

        @GetMapping("/test/items/{id}")
        void find(@PathVariable Long id) {
            throw new ResourceNotFoundException("Menu item");
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new ConflictException("DUPLICATE_TABLE", "Table T1 already exists");
        }

        @GetMapping("/test/disconnect")
        void disconnect() throws IOException {
            throw new IOException("Broken pipe");
        }

        @GetMapping("/test/crash")
        void crash() {
            throw new IllegalStateException("secret-detail");
        }
    }
}
