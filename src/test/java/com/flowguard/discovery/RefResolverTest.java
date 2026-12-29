package com.flowguard.discovery;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

@SuppressWarnings({"rawtypes", "unchecked"})
class RefResolverTest {

    private static final String YAML = """
            openapi: 3.0.3
            info: {title: Shop, version: "1"}
            paths: {}
            components:
              schemas:
                Order:
                  type: object
                  properties:
                    customer:
                      $ref: '#/components/schemas/Customer'
                    lines:
                      type: array
                      items:
                        type: object
                        properties:
                          price: {type: number}
                Customer:
                  allOf:
                    - $ref: '#/components/schemas/Person'
                    - type: object
                      properties:
                        discount: {type: integer}
                Person:
                  type: object
                  properties:
                    email: {type: string}
                    friends:
                      type: array
                      items:
                        $ref: '#/components/schemas/Person'
                Alias:
                  $ref: '#/components/schemas/Person'
                LoopA:
                  $ref: '#/components/schemas/LoopB'
                LoopB:
                  $ref: '#/components/schemas/LoopA'
            """;

    private final OpenAPI openApi =
            new OpenApiParser(JsonMapper.builder().build()).parse("api.yaml", YAML).openApi();
    private final RefResolver refs = new RefResolver(openApi);

    @Test
    void followsAReferenceThatPointsToAnotherReference() {
        assertThat(refs.resolve(refTo("Alias"))).containsSame(schema("Person"));
    }

    @Test
    void returnsNothingForAMissingOrEndlessReference() {
        assertThat(refs.resolve(refTo("Missing"))).isEmpty();
        assertThat(refs.resolve(refTo("LoopA"))).isEmpty();
        assertThat(refs.resolveAll(refTo("LoopA"))).isEmpty();
    }

    @Test
    void findsPropertiesInNestedSchemas() {
        assertThat(propertyNames(refs.resolveAll(refTo("Order"))))
                .containsExactlyInAnyOrder("customer", "lines", "price", "discount", "email", "friends");
    }

    @Test
    void visitsACircularSchemaOnce() {
        List<Schema> found = refs.resolveAll(refTo("Person"));

        assertThat(found).filteredOn(schema -> schema == schema("Person")).hasSize(1);
        assertThat(propertyNames(found)).containsExactlyInAnyOrder("email", "friends");
    }

    private static Schema refTo(String name) {
        return new Schema<>().$ref("#/components/schemas/" + name);
    }

    private Schema schema(String name) {
        return openApi.getComponents().getSchemas().get(name);
    }

    private static Set<String> propertyNames(List<Schema> schemas) {
        Set<String> names = new TreeSet<>();
        for (Schema schema : schemas) {
            Map<String, Schema> properties = schema.getProperties();
            if (properties != null) {
                names.addAll(properties.keySet());
            }
        }
        return names;
    }
}
