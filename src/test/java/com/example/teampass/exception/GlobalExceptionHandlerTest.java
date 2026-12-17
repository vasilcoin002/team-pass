package com.example.teampass.exception;

import com.example.teampass.dto.LoginRequest;
import jakarta.validation.Valid;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void domainAccessDenied_returns403WithApiErrorResponse() throws Exception {
        mockMvc.perform(get("/test/domain-access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("Not your department"))
                .andExpect(jsonPath("$.path").value("/test/domain-access-denied"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void springSecurityAccessDenied_returns403WithApiErrorResponse() throws Exception {
        mockMvc.perform(get("/test/security-access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value("Access Denied"))
                .andExpect(jsonPath("$.path").value("/test/security-access-denied"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void authenticationException_returns401WithApiErrorResponse() throws Exception {
        mockMvc.perform(get("/test/auth-error"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Invalid credentials"))
                .andExpect(jsonPath("$.path").value("/test/auth-error"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void conflictExceptions_return409WithApiErrorResponse() throws Exception {
        mockMvc.perform(get("/test/insufficient-budget"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Budget exceeded"))
                .andExpect(jsonPath("$.path").value("/test/insufficient-budget"));

        mockMvc.perform(get("/test/no-seats"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("No seats left"));

        mockMvc.perform(get("/test/already-exists"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Already exists"));
    }

    @Test
    void badRequestExceptions_return400WithApiErrorResponse() throws Exception {
        mockMvc.perform(get("/test/illegal-arg"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Invalid id"))
                .andExpect(jsonPath("$.path").value("/test/illegal-arg"));

        mockMvc.perform(get("/test/invalid-budget"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Negative budget"));
    }

    @Test
    void malformedJson_returns400WithApiErrorResponse() throws Exception {
        mockMvc.perform(post("/test/json")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.path").value("/test/json"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    void invalidRequestBody_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/test/validated")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message", containsString("email")))
                .andExpect(jsonPath("$.message", containsString("password")))
                .andExpect(jsonPath("$.path").value("/test/validated"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @RestController
    @RequestMapping("/test")
    static class TestController {

        @GetMapping("/domain-access-denied")
        void domainAccessDenied() {
            throw new AccessDeniedException("Not your department");
        }

        @GetMapping("/security-access-denied")
        void securityAccessDenied() {
            throw new org.springframework.security.access.AccessDeniedException("Access Denied");
        }

        @GetMapping("/auth-error")
        void authError() {
            throw new BadCredentialsException("Invalid credentials");
        }

        @GetMapping("/insufficient-budget")
        void insufficientBudget() {
            throw new InsufficientBudgetException("Budget exceeded");
        }

        @GetMapping("/no-seats")
        void noSeats() {
            throw new NoAvailableSeatsException("No seats left");
        }

        @GetMapping("/already-exists")
        void alreadyExists() {
            throw new AlreadyExistsException("Already exists");
        }

        @GetMapping("/illegal-arg")
        void illegalArg() {
            throw new IllegalArgumentException("Invalid id");
        }

        @GetMapping("/invalid-budget")
        void invalidBudget() {
            throw new InvalidBudgetException("Negative budget");
        }

        @PostMapping("/json")
        void json(@RequestBody Map<String, Object> body) {
        }

        @PostMapping("/validated")
        void validated(@Valid @RequestBody LoginRequest body) {
        }
    }
}
