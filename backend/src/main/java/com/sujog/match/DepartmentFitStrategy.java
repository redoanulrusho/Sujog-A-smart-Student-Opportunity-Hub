package com.sujog.match;

import com.sujog.domain.Opportunity;
import com.sujog.domain.StudentProfile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
class DepartmentFitStrategy implements MatchStrategy {

    @Override
    public Criterion evaluate(StudentProfile profile, Opportunity opportunity) {
        Set<String> allowed = Normalizer.keys(opportunity.getDepartments());
        if (allowed.isEmpty()) {
            return Criterion.notApplicable("department", "Department");
        }
        String label = "Open to " + String.join(", ", opportunity.getDepartments());
        String mine = Normalizer.key(profile.getDepartment());
        if (mine.isEmpty()) {
            return new Criterion("department", "Department", 0.5, 0.20, true, false, List.of(
                    new ChecklistItem(label, ChecklistItem.Status.UNKNOWN, "Add your department to your profile")));
        }
        boolean ok = allowed.stream().anyMatch(a -> a.equals(mine) || mine.contains(a) || a.contains(mine));
        return new Criterion("department", "Department", ok ? 1 : 0, 0.20, true, true, List.of(
                new ChecklistItem(label,
                        ok ? ChecklistItem.Status.MET : ChecklistItem.Status.UNMET,
                        "You study " + profile.getDepartment())));
    }
}
