package com.sujog.match;

import com.sujog.domain.Opportunity;
import com.sujog.domain.StudentProfile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
class InterestMatchStrategy implements MatchStrategy {

    @Override
    public Criterion evaluate(StudentProfile profile, Opportunity opportunity) {
        Set<String> interests = Normalizer.keys(profile.getInterests());
        if (interests.isEmpty()) {
            return Criterion.notApplicable("interests", "Interests");
        }
        String haystack = (opportunity.getTitle() + " " + String.join(" ", opportunity.getTags()) + " "
                + opportunity.getType().name().replace('_', ' ') + " " + opportunity.getOrganization())
                .toLowerCase(Locale.ROOT);
        long hits = interests.stream().filter(haystack::contains).count();
        double score = Math.min(1.0, (double) hits / Math.max(1, Math.min(3, interests.size())));
        return new Criterion("interests", "Interests", score, 0.20, true, false, List.of());
    }
}
