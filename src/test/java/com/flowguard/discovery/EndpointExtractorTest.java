package com.flowguard.discovery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class EndpointExtractorTest {

    private final OpenApiParser parser = new OpenApiParser(JsonMapper.builder().build());

    @Test
    void listsEveryMethodOfEveryPath() {
        List<Endpoint> endpoints = extract("3.0.3", """
                paths:
                  /orders:
                    get: {responses: {"200": {description: OK}}}
                    post: {responses: {"201": {description: Created}}}
                  /health:
                    get: {responses: {"200": {description: OK}}}
                """);

        assertThat(endpoints).extracting(Endpoint::getMethod, Endpoint::getPath)
                .containsExactly(tuple("GET", "/orders"), tuple("POST", "/orders"), tuple("GET", "/health"));
    }

    @Test
    void returnsNothingWhenTheFileHasNoPaths() {
        assertThat(extract("3.1.0", "components: {}\n")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            # whole document | this operation   | expected
            -                | -                | NONE
            [{key: []}]      | -                | REQUIRED
            [{key: []}]      | []               | NONE
            [{key: []}]      | [{}]             | NONE
            [{key: []}]      | [{}, {key: []}]  | OPTIONAL
            -                | [{key: []}]      | REQUIRED
            """)
    void findsTheAuthRequirement(String global, String operation, AuthRequirement expected) {
        String yaml = (global.equals("-") ? "" : "security: " + global + "\n") + """
                components:
                  securitySchemes:
                    key: {type: apiKey, in: header, name: X-Key}
                paths:
                  /orders:
                    get:
                      responses: {"200": {description: OK}}
                """ + (operation.equals("-") ? "" : "      security: " + operation + "\n");

        assertThat(extract("3.0.3", yaml)).singleElement()
                .extracting(Endpoint::getAuthRequirement).isEqualTo(expected);
    }

    @Test
    void combinesPathAndOperationParametersAndFollowsReferences() {
        List<Endpoint> endpoints = extract("3.0.3", """
                paths:
                  /orders/{id}:
                    parameters:
                      - {name: id, in: path, required: true, schema: {type: string}}
                      - {name: lang, in: header, schema: {type: string}}
                    get:
                      parameters:
                        - {name: id, in: path, required: true, schema: {type: integer}}
                        - $ref: '#/components/parameters/Page'
                      responses: {"200": {description: OK}}
                components:
                  parameters:
                    Page: {name: page, in: query, schema: {$ref: '#/components/schemas/PageNumber'}}
                  schemas:
                    PageNumber: {type: integer}
                """);

        assertThat(endpoints.getFirst().getParameters())
                .extracting(EndpointParameter::getName, EndpointParameter::getLocation,
                        EndpointParameter::getType, EndpointParameter::isRequired)
                .containsExactly(
                        tuple("id", "path", "integer", true),
                        tuple("lang", "header", "string", false),
                        tuple("page", "query", "integer", false));
    }

    @Test
    void readsTheTypeListOfOpenApi31() {
        List<Endpoint> endpoints = extract("3.1.0", """
                paths:
                  /orders:
                    get:
                      parameters:
                        - {name: q, in: query, schema: {type: [string, "null"]}}
                      responses: {"200": {description: OK}}
                """);

        assertThat(endpoints.getFirst().getParameters()).singleElement()
                .extracting(EndpointParameter::getType).isEqualTo("null, string");
    }

    private List<Endpoint> extract(String version, String body) {
        String yaml = "openapi: " + version + "\ninfo: {title: Shop, version: '1'}\n" + body;
        return new EndpointExtractor().extract(1L, parser.parse("api.yaml", yaml).openApi());
    }
}
