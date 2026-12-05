package com.sujog.match;

import com.sujog.domain.Opportunity;
import com.sujog.domain.StudentProfile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
class SkillMatchStrategy implements MatchStrategy {

    @Override
    public Criterion evaluate(StudentProfile profile, Opportunity opportunity) {
        Set<String> required = Normalizer.keys(opportunity.getRequiredSkills());
        if (required.isEmpty()) {
            return Criterion.notApplicable("skills", "Skills");
        }
        Set<String> have = Normalizer.keys(profile.getSkills());
        List<ChecklistItem> items = new ArrayList<>();
        int matched = 0;
        for (String skill : opportunity.getRequiredSkills()) {
            boolean ok = have.contains(Normalizer.key(skill));
            if (ok) {
                matched++;
            }
            items.add(new ChecklistItem(skill,
                    ok ? ChecklistItem.Status.MET : ChecklistItem.Status.UNMET,
                    ok ? "On your profile" : "Not on your profile yet"));
        }
        double score = (double) matched / required.size();
        return new Criterion("skills", "Skills", score, 0.35, true, false, items);
    }
}
