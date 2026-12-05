package com.sujog.service;

import com.sujog.domain.ApplicationStatus;
import com.sujog.domain.Opportunity;
import com.sujog.domain.StudentProfile;
import com.sujog.domain.User;
import com.sujog.dto.Dtos.CriterionView;
import com.sujog.dto.Dtos.MatchView;
import com.sujog.dto.Dtos.OpportunityView;
import com.sujog.dto.Dtos.UserView;
import com.sujog.match.MatchResult;
import com.sujog.match.MatchingService;
import com.sujog.state.ModerationStates;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ViewMapper {

    private final MatchingService matching;
    private final Clock clock;

    public ViewMapper(MatchingService matching, Clock clock) {
        this.matching = matching;
        this.clock = clock;
    }

    public UserView user(User u) {
        return new UserView(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.isEnabled());
    }

    public OpportunityView opportunity(Opportunity o, StudentProfile profile, ApplicationStatus saved, boolean withMatch) {
        MatchView match = null;
        if (profile != null && withMatch) {
            match = match(matching.evaluate(profile, o));
        }
        Long daysLeft = o.getDeadline() == null ? null
                : ChronoUnit.DAYS.between(LocalDate.now(clock), o.getDeadline());
        Set<String> actions = ModerationStates.of(o.getStatus()).allowedActions().stream()
                .map(Enum::name).collect(Collectors.toCollection(java.util.TreeSet::new));
        User by = o.getCreatedBy();
        return new OpportunityView(
                o.getId(), o.getTitle(), o.getOrganization(), o.getType(), o.getDescription(),
                o.getApplyUrl(), o.getLocation(), o.getDeadline(), daysLeft,
                o.getTags(), o.getLevels(), o.getDepartments(), o.getRequiredSkills(),
                o.getMinCgpa(), o.getEligibilityNotes(),
                o.getStatus(), actions, o.getSource(),
                by == null ? null : by.getId(), by == null ? null : by.getFullName(),
                o.getCreatedAt(), o.getPublishedAt(), match, saved);
    }

    private MatchView match(MatchResult r) {
        return new MatchView(r.score(), r.band(), r.eligible(),
                r.breakdown().stream()
                        .map(c -> new CriterionView(c.key(), c.label(), c.score(), c.weight()))
                        .toList(),
                r.checklist());
    }
}
