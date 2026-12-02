package com.sujog.match;

import com.sujog.domain.EducationLevel;
import com.sujog.domain.Opportunity;
import com.sujog.domain.StudentProfile;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MatchingServiceTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
    private final MatchingService matching = new MatchingService(List.of(
            new SkillMatchStrategy(), new DepartmentFitStrategy(), new LevelFitStrategy(),
            new CgpaStrategy(), new InterestMatchStrategy()), clock);

    @Test
    void fullFitScoresHighAndIsEligible() {
        MatchResult r = matching.evaluate(
                profile("CSE", EducationLevel.UNDERGRADUATE, "3.80", set("Java", "SQL")),
                listing(set("CSE"), set("UNDERGRADUATE"), "3.50", set("Java", "SQL")));

        assertThat(r.eligible()).isTrue();
        assertThat(r.score()).isGreaterThanOrEqualTo(80);
        assertThat(r.band()).isEqualTo("STRONG");
    }

    @Test
    void cgpaBelowTheMinimumMakesTheStudentIneligibleAndCapsTheScore() {
        MatchResult r = matching.evaluate(
                profile("CSE", EducationLevel.UNDERGRADUATE, "3.00", set("Java", "SQL")),
                listing(set("CSE"), set("UNDERGRADUATE"), "3.50", set("Java", "SQL")));

        assertThat(r.eligible()).isFalse();
        assertThat(r.score()).isLessThanOrEqualTo(40);
    }

    @Test
    void missingSkillsLowerTheScore() {
        StudentProfile p = profile("CSE", EducationLevel.UNDERGRADUATE, "3.80", set("Java"));
        int withAll = matching.evaluate(p, listing(set(), set(), null, set("Java"))).score();
        int withSome = matching.evaluate(p, listing(set(), set(), null, set("Java", "Docker", "Kubernetes"))).score();

        assertThat(withSome).isLessThan(withAll);
    }

    @Test
    void checklistStartsWithTheDeadlineItem() {
        Opportunity o = listing(set(), set(), null, set());
        o.setDeadline(LocalDate.parse("2026-11-20"));

        MatchResult r = matching.evaluate(profile("CSE", null, null, set()), o);

        assertThat(r.checklist().get(0).label()).isEqualTo("Applications have closed");
    }

    @Test
    void bandsFollowTheScoreThresholds() {
        assertThat(MatchingService.band(85)).isEqualTo("STRONG");
        assertThat(MatchingService.band(65)).isEqualTo("GOOD");
        assertThat(MatchingService.band(45)).isEqualTo("PARTIAL");
    }

    private static StudentProfile profile(String dept, EducationLevel level, String cgpa, Set<String> skills) {
        StudentProfile p = new StudentProfile(1L);
        p.setDepartment(dept);
        p.setLevel(level);
        p.setCgpa(cgpa == null ? null : new BigDecimal(cgpa));
        p.setSkills(skills);
        return p;
    }

    private static Opportunity listing(Set<String> depts, Set<String> levels, String minCgpa, Set<String> skills) {
        Opportunity o = new Opportunity();
        o.setDepartments(depts);
        o.setLevels(levels);
        o.setMinCgpa(minCgpa == null ? null : new BigDecimal(minCgpa));
        o.setRequiredSkills(skills);
        return o;
    }

    private static Set<String> set(String... values) {
        return new LinkedHashSet<>(List.of(values));
    }
}
