package com.flowguard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.swagger.v3.parser.OpenAPIV3Parser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Proves that the application starts and that the chosen library versions work together. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApplicationSetupTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void flywayCreatesTheUsersTable() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isZero();
    }

    @Test
    void databaseRejectsAnUppercaseEmail() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO users (email, password_hash, role) VALUES ('Admin@example.com', 'x', 'USER')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void requestsWithoutLoginAreRejected() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
    }

    @Test
    void springdocGeneratesOurApiDocs() throws Exception {
        mockMvc.perform(get("/v3/api-docs").with(user("test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());
    }

    @Test
    void swaggerParserReadsAnOpenApi3File() {
        String yaml = """
                openapi: 3.0.3
                info:
                  title: Sample
                  version: "1.0"
                paths:
                  /pets:
                    get:
                      responses:
                        "200":
                          description: OK
                """;

        var result = new OpenAPIV3Parser().readContents(yaml);

        assertThat(result.getMessages()).isEmpty();
        assertThat(result.getOpenAPI().getPaths()).containsOnlyKeys("/pets");
    }
}
