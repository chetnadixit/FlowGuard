package com.flowguard.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.flowguard.common.BadRequestException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class SpecFileReaderTest {

    private final SpecFileReader reader = new SpecFileReader(JsonMapper.builder().build());

    @ParameterizedTest
    @ValueSource(strings = {"api.json", "api.yaml", "api.yml", "API.YAML"})
    void acceptsJsonAndYamlFileNames(String name) {
        assertThat(reader.readFileName(name)).isEqualTo(name);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "api", "api.txt", "api.yaml.exe", "bad\nname.json"})
    void rejectsOtherFileNames(String name) {
        assertThatThrownBy(() -> reader.readFileName(name)).isInstanceOf(BadRequestException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"../../etc/api.yaml", "C:\\docs\\api.yaml"})
    void removesFoldersFromTheFileName(String name) {
        assertThat(reader.readFileName(name)).isEqualTo("api.yaml");
    }

    @Test
    void acceptsOpenApi3InBothFormats() {
        String json = "{\"openapi\": \"3.1.0\"}";
        String yaml = "openapi: 3.0.3\npaths: {}\n";

        assertThat(read("api.json", json)).isEqualTo(json);
        assertThat(read("api.yaml", yaml)).isEqualTo(yaml);
    }

    @Test
    void removesTheInvisibleMarkerThatSomeEditorsAdd() {
        assertThat(read("api.yaml", "\uFEFFopenapi: 3.0.3")).isEqualTo("openapi: 3.0.3");
    }

    @Test
    void rejectsSwagger2WithAHelpfulMessage() {
        assertRejected("api.yaml", "swagger: '2.0'", "Swagger 2 is not supported");
    }

    @Test
    void rejectsContentThatIsNotOpenApi3() {
        assertRejected("api.yaml", "  \n", "empty");
        assertRejected("api.yaml", "just some text", "not an OpenAPI document");
        assertRejected("api.yaml", "name: something else", "'openapi' field");
        assertRejected("api.yaml", "openapi: 4.0.0", "'openapi' field");
        assertRejected("api.json", "{\"openapi\": ", "not valid JSON");
        assertRejected("api.yaml", "openapi: [3", "not valid YAML");
    }

    @Test
    void rejectsBytesThatAreNotText() {
        byte[] bytes = {(byte) 0x89, 'P', 'N', 'G', (byte) 0xFF};

        assertThatThrownBy(() -> reader.readContent("api.yaml", bytes))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("UTF-8");
    }

    @Test
    void refusesAYamlTagThatWouldCreateAJavaObject() {
        assertRejected("api.yaml", "openapi: !!java.net.URL ['http://example.com']", "not valid YAML");
    }

    private String read(String fileName, String content) {
        return reader.readContent(fileName, content.getBytes(StandardCharsets.UTF_8));
    }

    private void assertRejected(String fileName, String content, String message) {
        assertThatThrownBy(() -> read(fileName, content))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(message);
    }
}
