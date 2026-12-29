package com.flowguard.discovery;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Lists the endpoints of a parsed document. */
@Component
public class EndpointExtractor {

    public List<Endpoint> extract(Long specId, OpenAPI openApi) {
        List<Endpoint> endpoints = new ArrayList<>();
        if (openApi.getPaths() == null) {
            return endpoints;
        }
        RefResolver refs = new RefResolver(openApi);

        openApi.getPaths().forEach((path, item) -> refs.resolve(item).ifPresent(pathItem ->
                pathItem.readOperationsMap().forEach((method, operation) -> {
                    Endpoint endpoint =
                            new Endpoint(specId, path, method.name(), findAuthRequirement(openApi, operation));
                    findParameters(pathItem, operation, refs).forEach(parameter -> endpoint.addParameter(
                            parameter.getName(),
                            parameter.getIn(),
                            findType(parameter, refs),
                            Boolean.TRUE.equals(parameter.getRequired())));
                    endpoints.add(endpoint);
                })));
        return endpoints;
    }

    /**
     * The document sets a default, and an operation can replace it. "security: []" on an operation
     * therefore removes the login. An empty {} in the list means that no login is also accepted.
     */
    public static AuthRequirement findAuthRequirement(OpenAPI openApi, Operation operation) {
        List<SecurityRequirement> security =
                operation.getSecurity() != null ? operation.getSecurity() : openApi.getSecurity();

        if (security == null || security.stream().allMatch(Map::isEmpty)) {
            return AuthRequirement.NONE;
        }
        return security.stream().anyMatch(Map::isEmpty) ? AuthRequirement.OPTIONAL : AuthRequirement.REQUIRED;
    }

    /** Parameters can be set for the whole path. One on the operation with the same name and place wins. */
    private static Collection<Parameter> findParameters(PathItem pathItem, Operation operation, RefResolver refs) {
        Map<List<String>, Parameter> parameters = new LinkedHashMap<>();
        addParameters(parameters, pathItem.getParameters(), refs);
        addParameters(parameters, operation.getParameters(), refs);
        return parameters.values();
    }

    private static void addParameters(
            Map<List<String>, Parameter> target, List<Parameter> source, RefResolver refs) {
        if (source == null) {
            return;
        }
        for (Parameter declared : source) {
            refs.resolve(declared)
                    // Incomplete parameters are already in the parser's warnings.
                    .filter(parameter -> parameter.getName() != null && parameter.getIn() != null)
                    .ifPresent(parameter ->
                            target.put(List.of(parameter.getIn(), parameter.getName()), parameter));
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static String findType(Parameter parameter, RefResolver refs) {
        if (parameter.getSchema() == null) {
            return null;
        }
        Schema schema = refs.resolve(parameter.getSchema()).orElse(null);
        if (schema == null) {
            return null;
        }
        // OpenAPI 3.0 has one type. 3.1 has a list, such as [string, null].
        if (schema.getTypes() != null && !schema.getTypes().isEmpty()) {
            return ((Collection<String>) schema.getTypes()).stream().sorted().collect(Collectors.joining(", "));
        }
        return schema.getType();
    }
}
