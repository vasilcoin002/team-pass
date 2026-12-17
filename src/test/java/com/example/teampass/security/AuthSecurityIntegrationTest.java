package com.example.teampass.security;

import com.example.teampass.model.department.Department;
import com.example.teampass.model.user.Email;
import com.example.teampass.model.user.Role;
import com.example.teampass.model.user.User;
import com.example.teampass.repository.DepartmentRepository;
import com.example.teampass.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UserRepository userRepository;

    private User employee;
    private User admin;
    private User inactiveUser;

    @TestConfiguration
    static class TestSecurityEndpointsConfig {
        @RestController
        static class DummyTestController {
            @GetMapping("/api/test/protected")
            public String protectedEndpoint() {
                return "ok";
            }

            @PreAuthorize("hasRole('ADMIN')")
            @GetMapping("/api/test/admin")
            public String adminEndpoint() {
                return "admin-ok";
            }
        }
    }

    @BeforeEach
    void setUp() {
        Department department = new Department();
        department.setName("SecurityTestDept");
        department.setDefaultMonthlyLimit(new BigDecimal("10000.00"));
        department = departmentRepository.save(department);

        employee = saveUser("emp.sec@teampass.test", "SEC-EMP-1", department, Role.EMPLOYEE, true);
        admin = saveUser("admin.sec@teampass.test", "SEC-ADM-1", department, Role.ADMIN, true);
        inactiveUser = saveUser("inactive.sec@teampass.test", "SEC-INA-1", department, Role.EMPLOYEE, false);
    }

    private User saveUser(String email, String personId, Department department, Role role, boolean active) {
        User user = User.builder()
                .email(new Email(email))
                .passwordHash(passwordEncoder.encode("secret123"))
                .name("Test")
                .surname("User")
                .personId(personId)
                .department(department)
                .role(role)
                .build();
        user.setActive(active);
        return userRepository.save(user);
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("token")
                .asText();
    }

    @Test
    void login_validCredentials_returnsValidJwtWithClaims() throws Exception {
        String token = loginAndGetToken("emp.sec@teampass.test", "secret123");

        Jwt jwt = jwtDecoder.decode(token);
        assertEquals("emp.sec@teampass.test", jwt.getSubject());
        assertEquals(employee.getId(), ((Number) jwt.getClaim("userId")).longValue());
        assertEquals(List.of("ROLE_EMPLOYEE"), jwt.getClaimAsStringList("roles"));
    }

    @Test
    void login_invalidPassword_isRejected() throws Exception {
        String body = """
                {"email":"emp.sec@teampass.test","password":"wrong-password"}
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void login_unknownEmail_isRejected() throws Exception {
        String body = """
                {"email":"unknown@teampass.test","password":"secret123"}
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void login_inactiveUser_isRejected() throws Exception {
        String body = """
                {"email":"inactive.sec@teampass.test","password":"secret123"}
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void protectedEndpoint_withoutToken_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/test/protected"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_withValidBearerToken_returnsOk() throws Exception {
        String token = loginAndGetToken("emp.sec@teampass.test", "secret123");

        mockMvc.perform(get("/api/test/protected")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void adminEndpoint_withEmployeeToken_returnsForbidden() throws Exception {
        String token = loginAndGetToken("emp.sec@teampass.test", "secret123");

        mockMvc.perform(get("/api/test/admin")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminEndpoint_withAdminToken_returnsOk() throws Exception {
        String token = loginAndGetToken("admin.sec@teampass.test", "secret123");

        mockMvc.perform(get("/api/test/admin")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void openApiDocs_withoutAuth_returnsOkWithBearerAuthAndLoginEndpoint() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("TeamPass API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/auth/login'].post").exists());
    }
}
