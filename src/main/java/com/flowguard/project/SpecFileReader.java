package com.flowguard.project;

import com.flowguard.common.BadRequestException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Checks that an uploaded file is what it claims to be, and returns its text. */
@Component
public class SpecFileReader {

    private static final int MAX_FILE_NAME_LENGTH = 255;

    private final ObjectMapper objectMapper;

    public SpecFileReader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** Returns the file name without any folder, for example "C:\docs\api.yaml" becomes "api.yaml". */
    public String readFileName(String originalName) {
        String name = originalName == null ? "" : originalName;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);

        if (!isJson(name) && !isYaml(name)) {
            throw new BadRequestException("Only .json, .yaml and .yml files are allowed");
        }
        if (name.length() > MAX_FILE_NAME_LENGTH || name.chars().anyMatch(Character::isISOControl)) {
            throw new BadRequestException("The file name is not valid");
        }
        return name;
    }

    /** The extension and the Content-Type header can lie, so this reads the content itself. */
    public String readContent(String fileName, byte[] bytes) {
        String content = decodeUtf8(bytes);
        if (content.isBlank()) {
            throw new BadRequestException("The file is empty");
        }

        Object document = isJson(fileName) ? parseJson(content) : parseYaml(content);
        if (!(document instanceof Map<?, ?> fields)) {
            throw new BadRequestException("The file is not an OpenAPI document");
        }
        if (fields.containsKey("swagger")) {
            throw new BadRequestException("Swagger 2 is not supported. Please convert the file to OpenAPI 3");
        }
        if (!String.valueOf(fields.get("openapi")).startsWith("3.")) {
            throw new BadRequestException("The file must have an 'openapi' field with version 3");
        }
        return content;
    }

    private static String decodeUtf8(byte[] bytes) {
        try {
            // newDecoder() fails on invalid bytes. new String(bytes) would silently replace them.
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            // Some Windows editors put an invisible marker (BOM) at the start of the file.
            return text.startsWith("\uFEFF") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw new BadRequestException("The file must be UTF-8 text");
        }
    }

    private Object parseJson(String content) {
        try {
            return objectMapper.readValue(content, Object.class);
        } catch (JacksonException e) {
            throw new BadRequestException("The file is not valid JSON");
        }
    }

    private static Object parseYaml(String content) {
        try {
            // SafeConstructor builds only simple types. YAML tags could otherwise create any Java object.
            return new Yaml(new SafeConstructor(new LoaderOptions())).load(content);
        } catch (YAMLException e) {
            throw new BadRequestException("The file is not valid YAML");
        }
    }

    private static boolean isJson(String fileName) {
        return fileName.toLowerCase(Locale.ROOT).endsWith(".json");
    }

    private static boolean isYaml(String fileName) {
        String name = fileName.toLowerCase(Locale.ROOT);
        return name.endsWith(".yaml") || name.endsWith(".yml");
    }
}
