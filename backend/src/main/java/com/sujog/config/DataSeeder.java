package com.sujog.config;

import com.sujog.domain.ApplicationStatus;
import com.sujog.domain.EducationLevel;
import com.sujog.domain.ModerationStatus;
import com.sujog.domain.NotificationType;
import com.sujog.domain.Opportunity;
import com.sujog.domain.OpportunityType;
import com.sujog.domain.Role;
import com.sujog.domain.SavedOpportunity;
import com.sujog.domain.SourceKind;
import com.sujog.domain.StudentProfile;
import com.sujog.domain.User;
import com.sujog.match.MatchResult;
import com.sujog.match.MatchingService;
import com.sujog.repository.OpportunityRepository;
import com.sujog.repository.SavedOpportunityRepository;
import com.sujog.repository.StudentProfileRepository;
import com.sujog.repository.UserRepository;
import com.sujog.service.NotificationService;
import com.sujog.service.SkillService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final AppProperties props;
    private final UserRepository users;
    private final StudentProfileRepository profiles;
    private final OpportunityRepository opportunities;
    private final SavedOpportunityRepository saved;
    private final MatchingService matching;
    private final NotificationService notifications;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final SkillService skills;

    public DataSeeder(AppProperties props, UserRepository users, StudentProfileRepository profiles,
                      OpportunityRepository opportunities, SavedOpportunityRepository saved,
                      MatchingService matching, NotificationService notifications,
                      PasswordEncoder encoder, Clock clock, SkillService skills) {
        this.props = props;
        this.users = users;
        this.profiles = profiles;
        this.opportunities = opportunities;
        this.saved = saved;
        this.matching = matching;
        this.notifications = notifications;
        this.encoder = encoder;
        this.clock = clock;
        this.skills = skills;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!props.seed().enabled() || users.count() > 0) {
            return;
        }
        String password = props.seed().adminPassword();
        if (password == null || password.isBlank()) {
            log.warn("SUJOG_SEED is on but SUJOG_SEED_PASSWORD is empty, so no demo data was created.");
            return;
        }

        User admin = user("admin@sujog.dev", "Nadia Rahman", Role.ADMIN, password);
        user("moderator@sujog.dev", "Imran Hossain", Role.MODERATOR, password);
        User contributor = user("contributor@sujog.dev", "Farhana Akter", Role.CONTRIBUTOR, password);
        User student = user("student@sujog.dev", "Tanvir Ahmed", Role.STUDENT, password);

        StudentProfile p = profiles.findById(student.getId()).orElseThrow();
        p.setUniversity("Khulna University of Engineering and Technology");
        p.setDepartment("CSE");
        p.setLevel(EducationLevel.UNDERGRADUATE);
        p.setCgpa(new BigDecimal("3.62"));
        p.setSkills(set("Java", "Python", "SQL", "React", "Git"));
        p.setInterests(set("open source", "research", "scholarship", "backend"));
        p.setBio("Third year student interested in backend systems and open source.");
        skills.link(p);
        profiles.save(p);

        List<Opportunity> published = new ArrayList<>();
        User by = contributor;

        published.add(add(by, "Padma Merit Scholarship for Undergraduates 2027", "Padma Education Trust",
                OpportunityType.SCHOLARSHIP, 24, "Dhaka",
                "A full tuition waiver and a monthly stipend for undergraduate students with an outstanding academic record. Recipients are also paired with a mentor from the trust's alumni network for the duration of the award.",
                set("merit", "tuition", "stipend"), set("UNDERGRADUATE"), set(), set(), "3.50",
                "Enrolled in the second year or above at a recognised university.\nCGPA of 3.50 or higher on the most recent transcript.\nNo other full-tuition award held at the same time.",
                "https://example.org/padma-merit"));

        published.add(add(by, "মেঘনা ফাউন্ডেশন উচ্চশিক্ষা বৃত্তি ২০২৭", "মেঘনা ফাউন্ডেশন",
                OpportunityType.SCHOLARSHIP, 17, "সারা দেশ",
                "স্নাতক ও স্নাতকোত্তর পর্যায়ের মেধাবী শিক্ষার্থীদের জন্য বার্ষিক বৃত্তি। নির্বাচিত শিক্ষার্থীরা প্রতি মাসে অনুদান এবং বছরে একটি গবেষণা সহায়তা পাবেন।",
                set("বৃত্তি", "উচ্চশিক্ষা", "মেধা"), set("UNDERGRADUATE", "MASTERS"), set(), set(), "3.00",
                "চলতি শিক্ষাবর্ষে কোনো স্বীকৃত বিশ্ববিদ্যালয়ে অধ্যয়নরত হতে হবে।\nসিজিপিএ ৩.০০ বা তার বেশি।\nআবেদনের সাথে সর্বশেষ ফলাফলের কপি জমা দিতে হবে।",
                "https://example.org/meghna-britti"));

        published.add(add(by, "Backend Engineering Intern (Java, Spring Boot)", "Karnaphuli Systems Ltd",
                OpportunityType.INTERNSHIP, 12, "Dhaka, hybrid",
                "Twelve weeks on the payments platform team, building and testing REST services in Java. You will pair with a senior engineer, ship at least one production feature and present it at the end of the programme.",
                set("backend", "java", "payments"), set("UNDERGRADUATE"), set("CSE"),
                set("Java", "Spring Boot", "SQL", "Git"), null,
                "Currently studying computer science or a closely related subject.\nComfortable reading and writing Java.\nAvailable for at least 12 weeks.",
                "https://example.org/karnaphuli-intern"));

        published.add(add(by, "Data Analytics Intern", "Jamuna Insights",
                OpportunityType.INTERNSHIP, 30, "Remote",
                "Work with the research team to clean survey data, build dashboards and write short findings for public reports. A good first role for students who enjoy turning numbers into plain language.",
                set("data", "analytics", "survey"), set("UNDERGRADUATE", "MASTERS"),
                set("CSE", "Economics", "Business"), set("Python", "SQL", "Excel"), null,
                "Working knowledge of Python or Excel.\nInterest in public policy or social research.",
                "https://example.org/jamuna-analytics"));

        published.add(add(by, "ইউআই/ইউএক্স ডিজাইন ইন্টার্ন", "সুরমা ডিজিটাল",
                OpportunityType.INTERNSHIP, 9, "ঢাকা",
                "মোবাইল অ্যাপের জন্য ব্যবহারকারী গবেষণা, ওয়্যারফ্রেম এবং প্রোটোটাইপ তৈরির কাজে ডিজাইন দলকে সহায়তা করবেন। ছয় মাসের মেয়াদ, মাসিক ভাতাসহ।",
                set("ডিজাইন", "ইন্টার্নশিপ", "ui/ux"), set("UNDERGRADUATE"), set(),
                set("Figma", "UI/UX"), null,
                "ফিগমা ব্যবহারে প্রাথমিক দক্ষতা।\nনিজের অন্তত দুটি ডিজাইন কাজের নমুনা।",
                "https://example.org/surma-design"));

        published.add(add(by, "Teesta Public Policy Fellowship", "Teesta Policy Institute",
                OpportunityType.FELLOWSHIP, 45, "Dhaka",
                "A nine month fellowship for postgraduate students to research a public policy question with a faculty advisor, culminating in a published policy brief and a presentation to government officials.",
                set("policy", "research", "writing"), set("MASTERS"), set(),
                set("Research", "Writing"), "3.20",
                "Enrolled in a master's programme.\nCGPA of 3.20 or higher.\nA two page research proposal is required with the application.",
                "https://example.org/teesta-fellowship"));

        published.add(add(by, "Young Researchers Fellowship in Machine Learning", "Rupsha Research Lab",
                OpportunityType.FELLOWSHIP, 21, "Khulna",
                "Join an active research group for six months. Fellows receive compute credits, weekly supervision and funding to present at one regional conference.",
                set("machine learning", "research", "python"), set("UNDERGRADUATE", "MASTERS"),
                set("CSE", "EEE", "Mathematics"), set("Python", "Machine Learning"), "3.40",
                "Strong foundation in programming and linear algebra.\nCGPA of 3.40 or higher.\nWillingness to commit ten hours a week.",
                "https://example.org/rupsha-ml"));

        published.add(add(by, "Women in Engineering Scholarship", "Sundarban Engineering Trust",
                OpportunityType.SCHOLARSHIP, 5, "Nationwide",
                "Supports women studying engineering with tuition support, a laptop grant and an industry mentor. Applications close soon.",
                set("engineering", "women", "tuition"), set("UNDERGRADUATE"),
                set("CSE", "EEE", "Civil Engineering", "Mechanical Engineering"), set(), "3.25",
                "Female student enrolled in an undergraduate engineering programme.\nCGPA of 3.25 or higher.",
                "https://example.org/sundarban-wie"));

        published.add(add(by, "Higher Secondary Excellence Award", "Brahmaputra Education Fund",
                OpportunityType.SCHOLARSHIP, 33, "Nationwide",
                "A one-time award for HSC students with outstanding results, to be used toward the first year of university.",
                set("hsc", "award"), set("HIGHER_SECONDARY"), set(), set(), null,
                "Currently enrolled in HSC or an equivalent programme.\nTop ten percent of the cohort at the institution.",
                "https://example.org/brahmaputra-award"));

        published.add(add(by, "Frontend Engineering Intern (React)", "Shitalakshya Labs",
                OpportunityType.INTERNSHIP, 3, "Narayanganj, onsite",
                "Build accessible interface components for a logistics dashboard used by warehouse teams. Code review from day one and a stipend throughout.",
                set("frontend", "react", "accessibility"), set("UNDERGRADUATE"), set("CSE"),
                set("React", "JavaScript", "TypeScript", "Git"), null,
                "Experience building at least one React project.\nFamiliarity with Git and pull requests.",
                "https://example.org/shitalakshya-frontend"));

        published.add(add(by, "Add pagination to the list command", "example-org/ledger-cli",
                OpportunityType.OPEN_SOURCE, null, "Remote",
                "The list command prints every entry at once, which gets unusable for large ledgers. Add --page and --page-size flags and cover them with tests. A maintainer has outlined the approach in the issue thread.",
                set("good first issue", "cli", "java"), set(), set(), set("Java", "Git"), null,
                "Open to contributors of any level. Comment on the issue to let the maintainers know you are working on it.",
                "https://github.com/example-org/ledger-cli/issues/142"));

        published.add(add(by, "Fix flaky date parsing test", "example-org/bangla-datetime",
                OpportunityType.OPEN_SOURCE, null, "Remote",
                "One test fails intermittently when the machine timezone differs from Asia/Dhaka. Pin the timezone in the fixture and add a regression case for Bangla numerals.",
                set("good first issue", "testing", "python", "bangla"), set(), set(), set("Python", "Git"), null,
                "Open to contributors of any level.",
                "https://github.com/example-org/bangla-datetime/issues/58"));

        published.add(add(by, "Improve Bengali font fallback in the docs site", "example-org/docs-kit",
                OpportunityType.OPEN_SOURCE, null, "Remote",
                "Pages with Bengali text fall back to a system font with poor conjunct rendering. Update the font stack and add a visual check to the docs build.",
                set("good first issue", "documentation", "css", "bangla"), set(), set(), set("CSS", "HTML"), null,
                "Open to contributors of any level.",
                "https://github.com/example-org/docs-kit/issues/311"));

        Instant now = Instant.now(clock);
        for (Opportunity o : published) {
            o.setStatus(ModerationStatus.PUBLISHED);
            o.setPublishedAt(now);
        }
        opportunities.saveAll(published);

        Opportunity pending = add(by, "Women in Data Science Internship", "Kirtankhola Analytics",
                OpportunityType.INTERNSHIP, 40, "Barishal",
                "Eight weeks of hands-on projects with a small data team. Submitted from a scanned circular.",
                set("data", "women"), set("UNDERGRADUATE"), set(), set("Python"), null,
                "Undergraduate student, any department.", "https://example.org/kirtankhola");
        pending.setSource(SourceKind.OCR);
        pending.setStatus(ModerationStatus.SUBMITTED);
        Opportunity verified = add(by, "Open Data Fellowship", "Karotoa Civic Lab",
                OpportunityType.FELLOWSHIP, 52, "Rajshahi",
                "Help local governments publish datasets that citizens can actually use. Verified and waiting to go live.",
                set("open data", "civic"), set("UNDERGRADUATE", "MASTERS"), set(), set("SQL"), null,
                "Interest in civic technology.", "https://example.org/karotoa");
        verified.setStatus(ModerationStatus.VERIFIED);
        opportunities.saveAll(List.of(pending, verified));

        track(student, published.get(0), ApplicationStatus.APPLIED, "Transcript and recommendation letter sent.");
        track(student, published.get(7), ApplicationStatus.PLANNING, "Need to confirm eligibility with the department office.");
        track(student, published.get(2), ApplicationStatus.SAVED, null);

        for (Opportunity o : published) {
            MatchResult r = matching.evaluate(p, o);
            if (r.eligible() && r.score() >= props.match().notifyThreshold()) {
                notifications.notify(student.getId(), NotificationType.MATCH,
                        r.score() + "% match: " + o.getTitle(), o.getOrganization(),
                        "/opportunities/" + o.getId(), "match:" + o.getId());
            }
        }
        notifications.notify(admin.getId(), NotificationType.MODERATION, "New submission to review",
                pending.getTitle() + " from " + pending.getOrganization(), "/moderation", "submitted:" + pending.getId());

        log.info("Seeded demo data. Sign in as admin@sujog.dev, moderator@sujog.dev, contributor@sujog.dev "
                + "or student@sujog.dev with the configured seed password.");
    }

    private User user(String email, String name, Role role, String password) {
        User u = new User();
        u.setEmail(email);
        u.setFullName(name);
        u.setRole(role);
        u.setPasswordHash(encoder.encode(password));
        users.save(u);
        profiles.save(new StudentProfile(u.getId()));
        return u;
    }

    private void track(User student, Opportunity o, ApplicationStatus status, String notes) {
        SavedOpportunity s = new SavedOpportunity();
        s.setUserId(student.getId());
        s.setOpportunity(o);
        s.setStatus(status);
        s.setNotes(notes);
        saved.save(s);
    }

    private Opportunity add(User by, String title, String org, OpportunityType type, Integer deadlineInDays,
                            String location, String description, Set<String> tags, Set<String> levels,
                            Set<String> departments, Set<String> skills, String minCgpa, String eligibility,
                            String url) {
        Opportunity o = new Opportunity();
        o.setTitle(title);
        o.setOrganization(org);
        o.setType(type);
        o.setLocation(location);
        o.setDescription(description);
        o.setTags(tags);
        o.setLevels(levels);
        o.setDepartments(departments);
        o.setRequiredSkills(skills);
        o.setMinCgpa(minCgpa == null ? null : new BigDecimal(minCgpa));
        o.setEligibilityNotes(eligibility);
        o.setApplyUrl(url);
        o.setDeadline(deadlineInDays == null ? null : LocalDate.now(clock).plusDays(deadlineInDays));
        o.setCreatedBy(by);
        o.setSource(SourceKind.MANUAL);
        this.skills.link(o);
        return opportunities.save(o);
    }

    private static Set<String> set(String... values) {
        return new LinkedHashSet<>(List.of(values));
    }
}
