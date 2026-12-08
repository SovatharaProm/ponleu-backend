package com.ponleu.util;

import java.util.LinkedHashSet;
import java.util.Set;
import tools.jackson.databind.JsonNode;

public final class JsonFields {

    private JsonFields() {
    }

    public static String names(JsonNode node) {
        Set<String> names = new LinkedHashSet<>();
        collect(node, "", names);
        return String.join(",", names);
    }

    private static void collect(JsonNode node, String path, Set<String> names) {
        if (node == null || node.isNull()) {
            return;
        }
        if (node.isArray()) {
            node.forEach(item -> collect(item, path + "[]", names));
            return;
        }
        if (!node.isObject() || isImage(node)) {
            names.add(path);
            return;
        }
        for (var property : node.properties()) {
            collect(property.getValue(), path.isEmpty() ? property.getKey() : path + "." + property.getKey(), names);
        }
    }

    private static boolean isImage(JsonNode node) {
        return node.has("contentType") && node.has("data");
    }
}
