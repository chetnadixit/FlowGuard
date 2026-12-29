package com.flowguard.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flowguard.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.Base64;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthIntegrationTest {

    // No controller answers here. 401 means security stopped the request; 404 means it was let through.
    private static final String PROTECTED_URL = "/api/no-such-page";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @BeforeEach
    void deleteUsers() {
        // Other test classes share this database, so also clear the rows that point to users.
        jdbc.execute("TRUNCATE users CASCADE");
    }

    @Test
    void aUserCanRegisterLogInAndUseTheToken() throws Exception {
        register("asha@example.com", "secret-password")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("asha@example.com"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(content().string(Matchers.not(containsString("assword"))));

        String token = loginAndGetToken("asha@example.com", "secret-password");

        callProtectedUrl(token).andExpect(status().isNotFound());
    }

    @Test
    void registrationIgnoresARoleSentByTheCaller() throws Exception {
        postJson("/api/auth/register", """
                {"email": "asha@example.com", "password": "secret-password", "role": "ADMIN"}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"));

        assertThat(userRepository.findByEmail("asha@example.com").orElseThrow().getRole()).isEqualTo(Role.USER);
    }

    @Test
    void theSameEmailCannotRegisterTwice() throws Exception {
        register("asha@example.com", "secret-password").andExpect(status().isCreated());

        register("ASHA@example.com", "other-password").andExpect(status().isConflict());
    }

    @Test
    void invalidFieldsAreReportedByName() throws Exception {
        register("not-an-email", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void aWrongPasswordAndAnUnknownEmailGetTheSameAnswer() throws Exception {
        register("asha@example.com", "secret-password");

        String wrongPassword = login("asha@example.com", "wrong-password")
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknownEmail = login("nobody@example.com", "wrong-password")
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        assertThat(wrongPassword).contains("Invalid email or password").isEqualTo(unknownEmail);
    }

    @Test
    void aRequestWithoutATokenIsRejected() throws Exception {
        mockMvc.perform(get(PROTECTED_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.detail").value("A valid access token is required"));
    }

    @Test
    void aTokenWithAChangedRoleIsRejected() throws Exception {
        register("asha@example.com", "secret-password");
        String[] parts = loginAndGetToken("asha@example.com", "secret-password").split("\\.");
        String claims = new String(Base64.getUrlDecoder().decode(parts[1])).replace("USER", "ADMIN");
        String forged = Base64.getUrlEncoder().withoutPadding().encodeToString(claims.getBytes());

        assertThat(claims).contains("ADMIN");
        callProtectedUrl(parts[0] + "." + forged + "." + parts[2]).andExpect(status().isUnauthorized());
    }

    @Test
    void anExpiredTokenIsRejected() throws Exception {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("1")
                .claim("role", "USER")
                .issuedAt(Instant.now().minusSeconds(7200))
                .expiresAt(Instant.now().minusSeconds(3600))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        callProtectedUrl(token).andExpect(status().isUnauthorized());
    }

    private ResultActions register(String email, String password) throws Exception {
        return postJson("/api/auth/register", credentials(email, password));
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/api/auth/login", credentials(email, password));
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = login(email, password)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private ResultActions callProtectedUrl(String token) throws Exception {
        return mockMvc.perform(get(PROTECTED_URL).header("Authorization", "Bearer " + token));
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String credentials(String email, String password) {
        return """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
    }
}
