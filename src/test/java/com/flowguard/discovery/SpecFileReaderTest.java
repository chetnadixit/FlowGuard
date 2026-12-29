package com.flowguard.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.flowguard.common.BadRequestException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SpecFileReaderTest {

    private final SpecFileReader reader = new SpecFileReader();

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
    void removesTheInvisibleMarkerThatSomeEditorsAdd() {
        byte[] bytes = "\uFEFFopenapi: 3.0.3".getBytes(StandardCharsets.UTF_8);

        assertThat(reader.readText(bytes)).isEqualTo("openapi: 3.0.3");
    }

    @Test
    void rejectsAnEmptyFileAndBytesThatAreNotText() {
        byte[] image = {(byte) 0x89, 'P', 'N', 'G', (byte) 0xFF};

        assertThatThrownBy(() -> reader.readText(" \n".getBytes())).hasMessageContaining("empty");
        assertThatThrownBy(() -> reader.readText(image)).hasMessageContaining("UTF-8");
    }
}
