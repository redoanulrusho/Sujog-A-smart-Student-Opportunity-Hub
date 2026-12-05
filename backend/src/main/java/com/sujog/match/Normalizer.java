package com.sujog.match;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

final class Normalizer {

    private Normalizer() {
    }

    static String key(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    static Set<String> keys(Collection<String> values) {
        return values.stream().map(Normalizer::key).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
    }
}
