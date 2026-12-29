package com.flowguard.project;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flowguard.TestcontainersConfiguration;
import com.flowguard.auth.Role;
import com.flowguard.auth.TokenService;
import com.flowguard.auth.User;
import com.flowguard.auth.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProjectIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private JdbcTemplate jdbc;

    private String asha;
    private String ravi;
    private String admin;

    @BeforeEach
    void createUsers() {
        jdbc.execute("TRUNCATE users CASCADE");
        asha = tokenFor("asha@example.com", Role.USER);
        ravi = tokenFor("ravi@example.com", Role.USER);
        admin = tokenFor("admin@example.com", Role.ADMIN);
    }

    @Test
    void usersListOnlyTheirOwnProjectsAndAnAdminListsAll() throws Exception {
        createProject(asha, "Shop");
        createProject(asha, "Bank");
        createProject(ravi, "Blog");

        list(asha, "").andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].name").value("Bank"));
        list(ravi, "").andExpect(jsonPath("$.totalItems").value(1));
        list(admin, "").andExpect(jsonPath("$.totalItems").value(3));
        list(asha, "?page=1&size=1").andExpect(jsonPath("$.items[0].name").value("Shop"))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void someoneElsesProjectLooksTheSameAsAMissingOne() throws Exception {
        long id = createProject(asha, "Shop");

        getProject(asha, id).andExpect(status().isOk());
        getProject(admin, id).andExpect(status().isOk());
        getProject(ravi, id).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Project not found"));
        getProject(ravi, id + 1000).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Project not found"));
    }

    @Test
    void invalidInputIsReportedByName() throws Exception {
        postProject(asha, "{\"name\": \" \"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
        mockMvc.perform(get("/api/projects?page=abc&size=500").header("Authorization", asha))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.page").value("has the wrong type"));
        mockMvc.perform(get("/api/projects?size=500").header("Authorization", asha))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").exists());
    }

    @Test
    void aTokenIsRequired() throws Exception {
        mockMvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
    }

    private String tokenFor(String email, Role role) {
        User user = userRepository.save(new User(email, "not-a-real-hash", role));
        return "Bearer " + tokenService.createToken(user).accessToken();
    }

    private long createProject(String token, String name) throws Exception {
        String body = postProject(token, "{\"name\": \"" + name + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private ResultActions postProject(String token, String json) throws Exception {
        return mockMvc.perform(post("/api/projects")
                .header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions getProject(String token, long id) throws Exception {
        return mockMvc.perform(get("/api/projects/" + id).header("Authorization", token));
    }

    private ResultActions list(String token, String query) throws Exception {
        return mockMvc.perform(get("/api/projects" + query).header("Authorization", token))
                .andExpect(status().isOk());
    }
}
