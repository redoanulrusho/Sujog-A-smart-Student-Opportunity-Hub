package com.sujog.match;

import com.sujog.domain.Opportunity;
import com.sujog.domain.StudentProfile;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class MatchingService {

    private static final int INELIGIBLE_CAP = 40;

    private final List<MatchStrategy> strategies;
    private final Clock clock;

    public MatchingService(List<MatchStrategy> strategies, Clock clock) {
        this.strategies = strategies;
        this.clock = clock;
    }

    public MatchResult evaluate(StudentProfile profile, Opportunity opportunity) {
        List<Criterion> criteria = strategies.stream()
                .map(s -> s.evaluate(profile, opportunity))
                .filter(Criterion::applicable)
                .toList();

        double weights = criteria.stream().mapToDouble(Criterion::weight).sum();
        double blended = criteria.stream().mapToDouble(c -> c.weight() * c.score()).sum();
        int score = weights == 0 ? 50 : (int) Math.round(100 * blended / weights);

        boolean eligible = criteria.stream().noneMatch(Criterion::failed);
        if (!eligible) {
            score = Math.min(score, INELIGIBLE_CAP);
        }

        List<ChecklistItem> checklist = new ArrayList<>();
        checklist.add(deadlineItem(opportunity));
        criteria.forEach(c -> checklist.addAll(c.items()));

        return new MatchResult(score, band(score), eligible, criteria, checklist);
    }

    private ChecklistItem deadlineItem(Opportunity o) {
        if (o.getDeadline() == null) {
            return new ChecklistItem("Applications are open", ChecklistItem.Status.MET, "No closing date listed");
        }
        boolean open = !o.getDeadline().isBefore(LocalDate.now(clock));
        return new ChecklistItem(open ? "Applications are open" : "Applications have closed",
                open ? ChecklistItem.Status.MET : ChecklistItem.Status.UNMET,
                "Closes " + o.getDeadline());
    }

    static String band(int score) {
        if (score >= 80) return "STRONG";
        if (score >= 60) return "GOOD";
        if (score >= 40) return "PARTIAL";
        return "LOW";
    }
}
