package com.sujog.match;

import java.util.List;

public record MatchResult(int score, String band, boolean eligible,
                          List<Criterion> breakdown, List<ChecklistItem> checklist) {
}
