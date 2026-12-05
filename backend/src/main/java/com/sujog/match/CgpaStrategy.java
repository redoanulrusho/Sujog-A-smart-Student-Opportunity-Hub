package com.sujog.match;

import com.sujog.domain.Opportunity;
import com.sujog.domain.StudentProfile;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
class CgpaStrategy implements MatchStrategy {

    @Override
    public Criterion evaluate(StudentProfile profile, Opportunity opportunity) {
        if (opportunity.getMinCgpa() == null) {
            return Criterion.notApplicable("cgpa", "CGPA");
        }
        String label = "CGPA of " + opportunity.getMinCgpa().toPlainString() + " or higher";
        if (profile.getCgpa() == null) {
            return new Criterion("cgpa", "CGPA", 0.5, 0.10, true, false, List.of(
                    new ChecklistItem(label, ChecklistItem.Status.UNKNOWN, "Add your CGPA to your profile")));
        }
        boolean ok = profile.getCgpa().compareTo(opportunity.getMinCgpa()) >= 0;
        return new Criterion("cgpa", "CGPA", ok ? 1 : 0, 0.10, true, true, List.of(
                new ChecklistItem(label,
                        ok ? ChecklistItem.Status.MET : ChecklistItem.Status.UNMET,
                        "Yours is " + profile.getCgpa().toPlainString())));
    }
}
