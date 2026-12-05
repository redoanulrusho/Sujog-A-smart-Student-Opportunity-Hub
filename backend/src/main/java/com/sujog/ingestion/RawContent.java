package com.sujog.ingestion;

import java.util.Map;

public record RawContent(String text, Map<String, String> hints) {

    public static RawContent of(String text) {
        return new RawContent(text, Map.of());
    }
}
