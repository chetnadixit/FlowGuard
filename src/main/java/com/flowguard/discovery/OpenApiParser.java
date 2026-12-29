package com.flowguard.discovery;

import com.flowguard.common.BadRequestException;
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.ObjectMapper;

/**
 * Turns the text of an uploaded file into an OpenAPI object, without trusting the file.
 *
 * <ol>
 *   <li>Read it as plain maps and lists.
 *   <li>Check its size once expanded, and refuse references to other places.
 *   <li>Give swagger-parser the checked data, never the original text.
 * </ol>
 */
@Component
public class OpenApiParser {

    private static final int MAX_WARNINGS = 20;

    private final ObjectMapper objectMapper;

    public OpenApiParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ParsedSpec parse(String fileName, String text) {
        Map<Object, Object> document = readDocument(fileName, text);
        checkVersion(document);
        List<String> warnings = new ArrayList<>(new DocumentChecker(document).check());

        // Off, so that swagger-parser never opens a URL or a local file. RefResolver follows internal ones.
        ParseOptions options = new ParseOptions();
        options.setResolve(false);
        SwaggerParseResult result =
                new OpenAPIV3Parser().readContents(objectMapper.writeValueAsString(document), null, options);

        if (result.getOpenAPI() == null) {
            throw new BadRequestException("The file is not a valid OpenAPI document");
        }
        if (result.getMessages() != null) {
            warnings.addAll(result.getMessages());
        }
        return new ParsedSpec(result.getOpenAPI(), warnings.stream().distinct().limit(MAX_WARNINGS).toList());
    }

    @SuppressWarnings("unchecked")
    private Map<Object, Object> readDocument(String fileName, String text) {
        boolean isJson = fileName.toLowerCase(Locale.ROOT).endsWith(".json");
        if ((isJson ? parseJson(text) : parseYaml(text)) instanceof Map<?, ?> document) {
            return (Map<Object, Object>) document;
        }
        throw new BadRequestException("The file is not an OpenAPI document");
    }

    // A repeated key is refused in both formats. Otherwise the last one would silently win,
    // and a second "/orders" could hide the first one from the scan.
    private Object parseJson(String text) {
        try {
            return objectMapper.readerFor(Object.class)
                    .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                    .readValue(text);
        } catch (JacksonException e) {
            throw new BadRequestException("The file is not valid JSON, or it has the same key twice");
        }
    }

    private static Object parseYaml(String text) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        try {
            // SafeConstructor builds only simple types. YAML tags could otherwise create any Java object.
            return new Yaml(new SafeConstructor(options)).load(text);
        } catch (YAMLException e) {
            throw new BadRequestException("The file is not valid YAML, or it has the same key twice");
        }
    }

    private static void checkVersion(Map<Object, Object> document) {
        if (document.containsKey("swagger")) {
            throw new BadRequestException("Swagger 2 is not supported. Please convert the file to OpenAPI 3");
        }
        String version = String.valueOf(document.get("openapi"));
        if (!version.equals("3.0") && !version.equals("3.1")
                && !version.startsWith("3.0.") && !version.startsWith("3.1.")) {
            throw new BadRequestException("The file must have an 'openapi' field with version 3.0 or 3.1");
        }
        // YAML reads an unquoted 3.0 as a number, but swagger-parser expects text.
        document.put("openapi", version);
    }
}
