package com.flowguard.discovery;

import com.flowguard.common.BadRequestException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Walks through every value in an uploaded document before swagger-parser sees it. */
class DocumentChecker {

    // A YAML alias repeats a part of the file. A few nested aliases can turn 1 KB into billions of
    // values ("billion laughs"), and an alias to itself never ends. Counting while we walk stops both.
    private static final int MAX_VALUES = 500_000;
    private static final int MAX_DEPTH = 100;

    private final Map<?, ?> document;
    private final List<String> warnings = new ArrayList<>();
    private int valueCount;

    DocumentChecker(Map<?, ?> document) {
        this.document = document;
    }

    /** Returns the internal references that lead nowhere. */
    List<String> check() {
        checkValue(document, 0);
        return warnings;
    }

    private void checkValue(Object value, int depth) {
        if (++valueCount > MAX_VALUES || depth > MAX_DEPTH) {
            throw new BadRequestException("The file is too large or too deeply nested");
        }
        switch (value) {
            case Map<?, ?> map -> map.forEach((key, child) -> {
                checkText(String.valueOf(key));
                if ("$ref".equals(key) && child instanceof String ref) {
                    checkReference(ref);
                }
                checkValue(child, depth + 1);
            });
            case List<?> list -> list.forEach(child -> checkValue(child, depth + 1));
            case String text -> checkText(text);
            case null, default -> { }
        }
    }

    private static void checkText(String text) {
        if (text.indexOf('\0') >= 0) {
            throw new BadRequestException("The file contains a character that is not allowed");
        }
    }

    private void checkReference(String ref) {
        if (!ref.startsWith("#/")) {
            // Fetching these would let an attacker make our server call any address (SSRF).
            throw new BadRequestException("References to other files or URLs are not allowed: " + ref);
        }
        if (!pointsToAComponent(ref)) {
            warnings.add("Reference was not followed: " + ref);
        }
    }

    /** RefResolver supports the form #/components/{type}/{name}. */
    private boolean pointsToAComponent(String ref) {
        String[] parts = ref.split("/");
        return parts.length == 4
                && parts[1].equals("components")
                && document.get("components") instanceof Map<?, ?> components
                && components.get(parts[2]) instanceof Map<?, ?> named
                && named.containsKey(parts[3]);
    }
}
