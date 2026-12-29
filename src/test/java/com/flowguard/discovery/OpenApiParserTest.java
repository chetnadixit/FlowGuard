package com.flowguard.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.flowguard.common.BadRequestException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class OpenApiParserTest {

    private static final String HEADER = """
            openapi: 3.0.3
            info:
              title: Shop
              version: "1.0"
            """;

    private final OpenApiParser parser = new OpenApiParser(JsonMapper.builder().build());

    @Test
    void readsYamlAndJson() {
        String json = """
                {"openapi": "3.1.0", "info": {"title": "Shop", "version": "1"}, "paths": {"/orders": {}}}
                """;

        assertThat(parseYaml("paths:\n  /orders: {}\n").openApi().getPaths()).containsOnlyKeys("/orders");
        assertThat(parser.parse("api.json", json).openApi().getPaths()).containsOnlyKeys("/orders");
    }

    @Test
    void readsAVersionWrittenWithoutQuotes() {
        String yaml = "openapi: 3.0\ninfo: {title: Shop, version: '1'}\npaths: {}\n";

        assertThat(parser.parse("api.yaml", yaml).openApi().getOpenapi()).isEqualTo("3.0");
    }

    @Test
    void rejectsFilesThatAreNotOpenApi3() {
        assertRejected("api.yaml", "swagger: '2.0'", "Swagger 2 is not supported");
        assertRejected("api.yaml", "openapi: 3.2.0", "version 3.0 or 3.1");
        assertRejected("api.yaml", "name: something else", "version 3.0 or 3.1");
        assertRejected("api.yaml", "just some text", "not an OpenAPI document");
        assertRejected("api.yaml", "openapi: [3", "not valid YAML");
        assertRejected("api.json", "{\"openapi\": ", "not valid JSON");
    }

    @Test
    void rejectsARepeatedKeyThatCouldHideAnEndpoint() {
        assertRejected("api.yaml", HEADER + "paths:\n  /a: {}\n  /a: {}\n", "same key twice");
        assertRejected("api.json", "{\"openapi\": \"3.0.3\", \"paths\": {\"/a\": {}, \"/a\": {}}}", "same key twice");
    }

    @Test
    void refusesAYamlTagThatWouldCreateAJavaObject() {
        assertRejected("api.yaml", "openapi: !!java.net.URL ['http://example.com']", "not valid YAML");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "http://example.com/api.yaml#/User",
        "//example.com/api.yaml",
        "file:///etc/passwd",
        "other.yaml#/components/schemas/User",
        "../secrets.yaml"
    })
    void rejectsAnExternalReference(String ref) {
        String yaml = HEADER + "paths: {}\ncomponents:\n  schemas:\n    User:\n      $ref: '" + ref + "'\n";

        assertRejected("api.yaml", yaml, "other files or URLs");
    }

    @Test
    void neverCallsTheAddressInAnExternalReference() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://localhost:" + server.getAddress().getPort() + "/api.yaml";

            assertRejected("api.yaml", HEADER + "paths:\n  /a:\n    $ref: '" + url + "'\n", "other files or URLs");
            assertThat(calls).hasValue(0);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void warnsAboutAnInternalReferenceThatLeadsNowhere() {
        ParsedSpec spec = parseYaml("""
                paths: {}
                components:
                  schemas:
                    Order:
                      $ref: '#/components/schemas/Missing'
                """);

        assertThat(spec.warnings()).contains("Reference was not followed: #/components/schemas/Missing");
    }

    @Test
    void rejectsAYamlFileThatExpandsToBillionsOfValues() {
        // Each level holds the level before it many times, using few aliases in total.
        StringBuilder bomb = new StringBuilder(HEADER).append("x0: &x0 [a, a, a, a, a, a, a, a, a, a]\n");
        for (int i = 1; i <= 8; i++) {
            String alias = "*x" + (i - 1);
            bomb.append("x%d: &x%d [%s]\n".formatted(i, i, String.join(", ", Collections.nCopies(6, alias))));
        }

        assertRejected("api.yaml", bomb.toString(), "too large or too deeply nested");
    }

    @Test
    void rejectsAYamlAliasThatContainsItself() {
        assertRejected("api.yaml", HEADER + "x-loop: &loop\n  again: *loop\n", "too large or too deeply nested");
    }

    @Test
    void rejectsACharacterThatPostgresCannotStore() {
        assertRejected("api.json", "{\"openapi\": \"3.0.3\", \"paths\": {\"/a\\u0000\": {}}}", "not allowed");
    }

    private ParsedSpec parseYaml(String body) {
        return parser.parse("api.yaml", HEADER + body);
    }

    private void assertRejected(String fileName, String text, String message) {
        assertThatThrownBy(() -> parser.parse(fileName, text))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(message);
    }
}
