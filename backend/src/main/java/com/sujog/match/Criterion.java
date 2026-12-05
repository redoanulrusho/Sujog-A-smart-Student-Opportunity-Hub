package com.sujog.match;

import java.util.List;

public record Criterion(String key, String label, double score, double weight,
                        boolean applicable, boolean blocking, List<ChecklistItem> items) {

    public static Criterion notApplicable(String key, String label) {
        return new Criterion(key, label, 0, 0, false, false, List.of());
    }

    public boolean failed() {
        return blocking && items.stream().anyMatch(i -> i.status() == ChecklistItem.Status.UNMET);
    }
}
