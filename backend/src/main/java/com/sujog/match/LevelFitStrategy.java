package com.sujog.match;

import com.sujog.domain.EducationLevel;
import com.sujog.domain.Opportunity;
import com.sujog.domain.StudentProfile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
class LevelFitStrategy implements MatchStrategy {

    @Override
    public Criterion evaluate(StudentProfile profile, Opportunity opportunity) {
        if (opportunity.getLevels().isEmpty()) {
            return Criterion.notApplicable("level", "Level of study");
        }
        String label = "For " + opportunity.getLevels().stream()
                .map(LevelFitStrategy::pretty).collect(Collectors.joining(", ")).toLowerCase();
        EducationLevel level = profile.getLevel();
        if (level == null) {
            return new Criterion("level", "Level of study", 0.5, 0.15, true, false, List.of(
                    new ChecklistItem(label, ChecklistItem.Status.UNKNOWN, "Add your level of study to your profile")));
        }
        boolean ok = opportunity.getLevels().contains(level.name());
        return new Criterion("level", "Level of study", ok ? 1 : 0, 0.15, true, true, List.of(
                new ChecklistItem(label,
                        ok ? ChecklistItem.Status.MET : ChecklistItem.Status.UNMET,
                        "You are in " + pretty(level.name()).toLowerCase())));
    }

    private static String pretty(String name) {
        return name.replace('_', ' ').charAt(0) + name.replace('_', ' ').substring(1).toLowerCase();
    }
}
