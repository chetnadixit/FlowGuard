package com.flowguard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.swagger.v3.parser.OpenAPIV3Parser;
import java.util.List;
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
    void flywayCreatesTheTables() {
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'", String.class);

        assertThat(tables).contains("users", "projects", "api_specs", "endpoints", "endpoint_parameters");
    }

    @Test
    void databaseRejectsAnUppercaseEmail() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO users (email, password_hash, role) VALUES ('Admin@example.com', 'x', 'USER')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void springdocGeneratesOurApiDocs() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("FlowGuard API"));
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
