package com.flowguard.discovery;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Follows references inside one document, such as #/components/schemas/User.
 * The result is empty when a reference leads nowhere or only back to itself.
 */
public class RefResolver {

    private final Components components;

    public RefResolver(OpenAPI openApi) {
        this.components = openApi.getComponents() == null ? new Components() : openApi.getComponents();
    }

    public Optional<PathItem> resolve(PathItem pathItem) {
        return follow(pathItem, PathItem::get$ref, "pathItems", components.getPathItems());
    }

    public Optional<Parameter> resolve(Parameter parameter) {
        return follow(parameter, Parameter::get$ref, "parameters", components.getParameters());
    }

    public Optional<RequestBody> resolve(RequestBody body) {
        return follow(body, RequestBody::get$ref, "requestBodies", components.getRequestBodies());
    }

    public Optional<ApiResponse> resolve(ApiResponse response) {
        return follow(response, ApiResponse::get$ref, "responses", components.getResponses());
    }

    @SuppressWarnings("rawtypes") // swagger-parser itself uses Schema without a type.
    public Optional<Schema> resolve(Schema schema) {
        return follow(schema, Schema::get$ref, "schemas", components.getSchemas());
    }

    /**
     * Returns the schema and every schema nested inside it, with references followed. Each one appears
     * once, so a circular schema (a User has friends, who are Users) does not loop forever.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public List<Schema> resolveAll(Schema root) {
        List<Schema> found = new ArrayList<>();
        // Compares objects by identity: two different schemas with equal content must both be visited.
        Set<Schema> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Schema> waiting = new ArrayDeque<>();
        addIfPresent(waiting, root);

        while (!waiting.isEmpty()) {
            Schema next = waiting.pop();
            // In OpenAPI 3.1 a schema can have a $ref and its own fields, so keep both.
            if (!visited.add(next)) {
                continue;
            }
            if (next.get$ref() == null) {
                found.add(next);
            } else {
                resolve(next).ifPresent(waiting::push);
                if (next.getProperties() != null) {
                    found.add(next);
                }
            }
            addChildren(waiting, next);
        }
        return found;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addChildren(Deque<Schema> waiting, Schema schema) {
        if (schema.getProperties() != null) {
            addAll(waiting, schema.getProperties().values());
        }
        if (schema.getPatternProperties() != null) {
            addAll(waiting, schema.getPatternProperties().values());
        }
        addAll(waiting, schema.getAllOf());
        addAll(waiting, schema.getOneOf());
        addAll(waiting, schema.getAnyOf());
        addAll(waiting, schema.getPrefixItems());
        addIfPresent(waiting, schema.getItems());
        if (schema.getAdditionalProperties() instanceof Schema additional) {
            waiting.push(additional);
        }
    }

    @SuppressWarnings("rawtypes")
    private static void addAll(Deque<Schema> waiting, Collection<Schema> schemas) {
        if (schemas != null) {
            schemas.forEach(schema -> addIfPresent(waiting, schema));
        }
    }

    @SuppressWarnings("rawtypes")
    private static void addIfPresent(Deque<Schema> waiting, Schema schema) {
        if (schema != null) {
            waiting.push(schema);
        }
    }

    /** One reference can point to another, so keep going until there is none left. */
    private static <T> Optional<T> follow(T start, Function<T, String> refOf, String type, Map<String, T> named) {
        String prefix = "#/components/" + type + "/";
        Set<String> seen = new HashSet<>();
        T current = start;

        while (current != null && refOf.apply(current) != null) {
            String ref = refOf.apply(current);
            if (named == null || !ref.startsWith(prefix) || !seen.add(ref)) {
                return Optional.empty();
            }
            current = named.get(ref.substring(prefix.length()));
        }
        return Optional.ofNullable(current);
    }
}
