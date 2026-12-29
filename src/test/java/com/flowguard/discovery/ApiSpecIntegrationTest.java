package com.flowguard.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flowguard.TestcontainersConfiguration;
import com.flowguard.auth.Role;
import com.flowguard.auth.TokenService;
import com.flowguard.auth.User;
import com.flowguard.auth.UserRepository;
import com.flowguard.project.Project;
import com.flowguard.project.ProjectRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Runs on a real port, because MockMvc skips the server's upload size limit. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApiSpecIntegrationTest {

    private static final String SPEC = """
            openapi: 3.0.3
            info: {title: Shop, version: "1"}
            security:
              - key: []
            paths:
              /orders/{id}:
                get:
                  parameters:
                    - {name: id, in: path, required: true, schema: {type: integer}}
                  responses: {"200": {description: OK}}
              /health:
                get:
                  security: []
                  responses: {"200": {description: OK}}
            components:
              securitySchemes:
                key: {type: apiKey, in: header, name: X-Key}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private JdbcTemplate jdbc;

    @LocalServerPort
    private int port;

    private String owner;
    private String stranger;
    private String admin;
    private long projectId;

    @BeforeEach
    void createAProject() {
        jdbc.execute("TRUNCATE users CASCADE");
        User asha = userRepository.save(new User("asha@example.com", "not-a-real-hash", Role.USER));
        owner = tokenFor(asha);
        stranger = tokenFor(userRepository.save(new User("ravi@example.com", "not-a-real-hash", Role.USER)));
        admin = tokenFor(userRepository.save(new User("admin@example.com", "not-a-real-hash", Role.ADMIN)));
        projectId = projectRepository.save(new Project(asha.getId(), "Shop", null)).getId();
    }

    @Test
    void uploadingAFileSavesItsEndpoints() throws Exception {
        upload(owner, "api.yaml", SPEC)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("api.yaml"))
                .andExpect(jsonPath("$.endpointCount").value(2))
                .andExpect(jsonPath("$.warnings").isEmpty());

        listEndpoints(owner, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].method").value("GET"))
                .andExpect(jsonPath("$.items[0].path").value("/orders/{id}"))
                .andExpect(jsonPath("$.items[0].authRequirement").value("REQUIRED"))
                .andExpect(jsonPath("$.items[0].parameters[0].name").value("id"))
                .andExpect(jsonPath("$.items[0].parameters[0].type").value("integer"))
                .andExpect(jsonPath("$.items[1].authRequirement").value("NONE"));
        listEndpoints(owner, "?page=1&size=1").andExpect(jsonPath("$.items[0].path").value("/health"));
    }

    @Test
    void theLatestFileIsShownAndOlderOnesAreKept() throws Exception {
        upload(owner, "api.yaml", SPEC);
        upload(owner, "api.json", """
                {"openapi": "3.1.0", "info": {"title": "Shop", "version": "2"}, "paths": {
                  "/new": {"post": {"responses": {"200": {"description": "OK"}}}}}}
                """).andExpect(status().isCreated());

        listEndpoints(owner, "")
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].path").value("/new"));
        assertThat(count("api_specs")).isEqualTo(2);
        assertThat(count("endpoints")).isEqualTo(3);
    }

    @Test
    void onlyTheOwnerCanUploadButAnAdminCanRead() throws Exception {
        upload(owner, "api.yaml", SPEC).andExpect(status().isCreated());

        upload(stranger, "api.yaml", SPEC).andExpect(status().isNotFound());
        upload(admin, "api.yaml", SPEC).andExpect(status().isForbidden());
        listEndpoints(stranger, "").andExpect(status().isNotFound());
        listEndpoints(admin, "").andExpect(status().isOk());
    }

    @Test
    void aRejectedFileIsNotSaved() throws Exception {
        upload(owner, "api.txt", SPEC).andExpect(status().isBadRequest());
        upload(owner, "api.yaml", SPEC + "x-other: {$ref: 'http://example.com/api.yaml'}\n")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "References to other files or URLs are not allowed: http://example.com/api.yaml"));

        assertThat(count("api_specs")).isZero();
    }

    @Test
    void aProjectWithoutAFileHasNoEndpointList() throws Exception {
        listEndpoints(owner, "").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("This project has no OpenAPI file yet"));
    }

    @Test
    void aFileOverTwoMegabytesIsRejected() throws Exception {
        assertThat(uploadToRealServer(1_900_000)).isEqualTo(201);
        assertThat(uploadToRealServer(2_200_000)).isEqualTo(413);
    }

    private String tokenFor(User user) {
        return "Bearer " + tokenService.createToken(user).accessToken();
    }

    private int count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    private ResultActions upload(String token, String fileName, String text) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", fileName, null, text.getBytes());
        return mockMvc.perform(
                multipart("/api/projects/" + projectId + "/spec").file(file).header("Authorization", token));
    }

    private ResultActions listEndpoints(String token, String query) throws Exception {
        return mockMvc.perform(
                get("/api/projects/" + projectId + "/endpoints" + query).header("Authorization", token));
    }

    private int uploadToRealServer(int fileSize) throws Exception {
        String body = "--xyz\r\nContent-Disposition: form-data; name=\"file\"; filename=\"api.yaml\"\r\n\r\n"
                + SPEC + "#".repeat(fileSize - SPEC.length()) + "\r\n--xyz--\r\n";
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/api/projects/" + projectId + "/spec"))
                .header("Authorization", owner)
                .header("Content-Type", "multipart/form-data; boundary=xyz")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode();
        }
    }
}
