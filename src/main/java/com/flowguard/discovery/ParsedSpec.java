package com.flowguard.discovery;

import io.swagger.v3.oas.models.OpenAPI;
import java.util.List;

/** The uploaded file as Java objects, plus notes about the parts that could not be read. */
public record ParsedSpec(OpenAPI openApi, List<String> warnings) {
}
