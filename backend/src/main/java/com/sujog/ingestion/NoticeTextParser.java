package com.sujog.ingestion;

import com.sujog.domain.EducationLevel;
import com.sujog.domain.OpportunityType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class NoticeTextParser {

    private static final String BN_DIGITS = "০১২৩৪৫৬৭৮৯";

    private static final Map<String, Integer> MONTHS = new HashMap<>();

    static {
        String[] en = {"january", "february", "march", "april", "may", "june", "july", "august",
                "september", "october", "november", "december"};
        for (int i = 0; i < en.length; i++) {
            MONTHS.put(en[i], i + 1);
            MONTHS.put(en[i].substring(0, 3), i + 1);
        }
        MONTHS.put("sept", 9);
        String[] bn = {"জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট",
                "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"};
        for (int i = 0; i < bn.length; i++) {
            MONTHS.put(bn[i], i + 1);
        }
        MONTHS.put("জানুয়ারী", 1);
        MONTHS.put("ফেব্রুয়ারী", 2);
        MONTHS.put("আগষ্ট", 8);
    }

    private static final String MONTH_ALT = MONTHS.keySet().stream()
            .sorted(Comparator.comparingInt(String::length).reversed())
            .map(Pattern::quote)
            .collect(Collectors.joining("|"));

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final Pattern DMY_NUMERIC =
            Pattern.compile("(?<!\\d)(\\d{1,2})\\s*[/.\\-]\\s*(\\d{1,2})\\s*[/.\\-]\\s*(\\d{4})(?!\\d)");
    private static final Pattern ISO_DATE =
            Pattern.compile("(?<!\\d)(\\d{4})-(\\d{1,2})-(\\d{1,2})(?!\\d)");
    private static final Pattern D_MONTH_Y = Pattern.compile(
            "(?<!\\d)(\\d{1,2})(?:st|nd|rd|th)?\\s*(?:of\\s+)?(" + MONTH_ALT + ")\\.?,?\\s*(\\d{4})(?!\\d)", FLAGS);
    private static final Pattern MONTH_D_Y = Pattern.compile(
            "(" + MONTH_ALT + ")\\.?\\s*(\\d{1,2})(?:st|nd|rd|th)?,?\\s*(\\d{4})(?!\\d)", FLAGS);

    private static final List<String> DEADLINE_WORDS = List.of(
            "deadline", "last date", "apply by", "applications close", "closing date", "closes on",
            "due date", "submit by", "submission date", "শেষ তারিখ", "আবেদনের শেষ", "শেষ সময়",
            "সময়সীমা", "শেষ দিন", "আবেদন করার শেষ", "আবেদনের সময়");

    private static final Pattern ELIGIBILITY_HEADING = Pattern.compile(
            "^\\W*(eligibility(?:\\s+criteria)?|requirements?|who\\s+can\\s+apply|qualifications?|"
                    + "আবেদনের\\s+যোগ্যতা|শিক্ষাগত\\s+যোগ্যতা|যোগ্যতা|শর্তাবলী|শর্তাবলি)(?![\\p{L}\\p{M}])\\W*(.*)$", FLAGS);
    private static final Pattern OTHER_HEADING = Pattern.compile(
            "^\\W*(how\\s+to\\s+apply|apply|application\\s+process|deadline|benefits?|documents?|"
                    + "required\\s+documents|about|আবেদন|কীভাবে|সুবিধা|প্রয়োজনীয়\\s+কাগজ|শেষ\\s+তারিখ)\\b.*$", FLAGS);
    private static final Pattern BULLET = Pattern.compile("^\\s*(?:[-•*●▪◦]|\\d{1,2}[.)])\\s+");
    private static final Pattern GENERIC_TITLE = Pattern.compile(
            "^\\W*(notice|circular|advertisement|বিজ্ঞপ্তি|বিজ্ঞাপন|নোটিশ)\\W*$", FLAGS);
    private static final Pattern ORG_LABEL = Pattern.compile(
            "^\\W*(?:organi[sz]ed\\s+by|offered\\s+by|issued\\s+by|আয়োজনে|প্রদানকারী)\\s*[:\\-–]\\s*(.+)$", FLAGS);
    private static final Pattern LOCATION = Pattern.compile(
            "^\\W*(?:location|venue|place|স্থান|ঠিকানা)\\s*[:\\-–]\\s*(.+)$", FLAGS);
    private static final Pattern URL = Pattern.compile("https?://[^\\s)>\\]]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern CGPA = Pattern.compile(
            "(?:cgpa|gpa|সিজিপিএ|জিপিএ)[^0-9\\n]{0,25}(\\d(?:\\.\\d{1,2})?)", FLAGS);

    private static final List<String> ORG_WORDS = List.of(
            "university", "foundation", "bank", "limited", "ltd", "institute", "ministry", "authority",
            "council", "commission", "trust", "college", "বিশ্ববিদ্যালয়", "ফাউন্ডেশন", "ব্যাংক",
            "লিমিটেড", "ইনস্টিটিউট", "মন্ত্রণালয়", "কর্তৃপক্ষ", "কলেজ", "ট্রাস্ট", "পরিষদ", "কমিশন");

    private static final Map<OpportunityType, Pattern> TYPE_WORDS = new LinkedHashMap<>();

    static {
        TYPE_WORDS.put(OpportunityType.INTERNSHIP,
                Pattern.compile("\\bintern(?:ship)?s?\\b|ইন্টার্ন", FLAGS));
        TYPE_WORDS.put(OpportunityType.FELLOWSHIP, Pattern.compile("fellowship|ফেলোশিপ", FLAGS));
        TYPE_WORDS.put(OpportunityType.SCHOLARSHIP,
                Pattern.compile("scholarship|stipend|tuition\\s+waiver|বৃত্তি|উপবৃত্তি", FLAGS));
        TYPE_WORDS.put(OpportunityType.OPEN_SOURCE, Pattern.compile("open[\\s-]source|good\\s+first\\s+issue", FLAGS));
    }

    private static final Map<String, String> SKILLS = new LinkedHashMap<>();

    static {
        String[] names = {"Java", "Python", "JavaScript", "TypeScript", "React", "Spring Boot", "Spring", "SQL",
                "PostgreSQL", "MySQL", "Docker", "Kubernetes", "Git", "GitHub", "C++", "C#", ".NET", "Node.js",
                "Machine Learning", "Deep Learning", "Data Analysis", "Data Science", "Excel", "Figma", "UI/UX",
                "Linux", "AWS", "HTML", "CSS", "Communication", "Writing", "Research", "Public Speaking",
                "Leadership"};
        for (String n : names) {
            SKILLS.put(n.toLowerCase(Locale.ROOT), n);
        }
        SKILLS.put("nodejs", "Node.js");
        SKILLS.put("পাইথন", "Python");
        SKILLS.put("জাভাস্ক্রিপ্ট", "JavaScript");
    }

    private static final Map<String, Pattern> DEPARTMENTS = new LinkedHashMap<>();

    static {
        DEPARTMENTS.put("CSE", Pattern.compile("\\b(?:cse|computer\\s+science(?:\\s+and\\s+engineering)?)\\b|কম্পিউটার\\s+সায়েন্স", FLAGS));
        DEPARTMENTS.put("EEE", Pattern.compile("\\b(?:eee|electrical(?:\\s+and\\s+electronic)?(?:\\s+engineering)?)\\b", FLAGS));
        DEPARTMENTS.put("Mechanical Engineering", Pattern.compile("\\bmechanical\\b", FLAGS));
        DEPARTMENTS.put("Civil Engineering", Pattern.compile("\\bcivil\\b", FLAGS));
        DEPARTMENTS.put("Business", Pattern.compile("\\b(?:bba|business\\s+administration)\\b", FLAGS));
        DEPARTMENTS.put("Economics", Pattern.compile("\\beconomics\\b|অর্থনীতি", FLAGS));
        DEPARTMENTS.put("Physics", Pattern.compile("\\bphysics\\b|পদার্থবিজ্ঞান", FLAGS));
        DEPARTMENTS.put("Mathematics", Pattern.compile("\\bmathematics\\b|গণিত", FLAGS));
        DEPARTMENTS.put("Law", Pattern.compile("\\bllb\\b|\\blaw\\b|আইন", FLAGS));
        DEPARTMENTS.put("Pharmacy", Pattern.compile("\\bpharmacy\\b|ফার্মেসি", FLAGS));
    }

    public OpportunityDraft parse(String rawText) {
        String text = normalizeDigits(rawText == null ? "" : rawText).replace("\r", "");
        List<String> lines = text.lines().map(String::strip).toList();

        OpportunityDraft draft = new OpportunityDraft();
        Map<String, Boolean> found = draft.getDetected();

        int titleIndex = -1;
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i);
            if (l.length() >= 6 && l.codePoints().anyMatch(Character::isLetter) && !GENERIC_TITLE.matcher(l).matches()) {
                titleIndex = i;
                draft.setTitle(l.length() > 160 ? l.substring(0, 160) : l);
                break;
            }
        }
        found.put("title", titleIndex >= 0);

        String org = "";
        for (String l : lines) {
            Matcher m = ORG_LABEL.matcher(l);
            if (m.matches()) {
                org = m.group(1).strip();
                break;
            }
        }
        if (org.isEmpty()) {
            for (int i = 0; i < lines.size(); i++) {
                String l = lines.get(i);
                String lower = l.toLowerCase(Locale.ROOT);
                if (i != titleIndex && l.length() <= 80 && ORG_WORDS.stream().anyMatch(lower::contains)) {
                    org = l;
                    break;
                }
            }
        }
        draft.setOrganization(org);
        found.put("organization", !org.isEmpty());

        OpportunityType bestType = null;
        int bestCount = 0;
        for (var e : TYPE_WORDS.entrySet()) {
            int c = 0;
            Matcher m = e.getValue().matcher(text);
            while (m.find()) {
                c++;
            }
            if (c > bestCount) {
                bestCount = c;
                bestType = e.getKey();
            }
        }
        draft.setType(bestType != null ? bestType : OpportunityType.SCHOLARSHIP);
        found.put("type", bestType != null);

        LocalDate deadline = null;
        boolean confident = false;
        for (int i = 0; i < lines.size() && deadline == null; i++) {
            String lower = lines.get(i).toLowerCase(Locale.ROOT);
            if (DEADLINE_WORDS.stream().anyMatch(lower::contains)) {
                List<LocalDate> here = datesIn(lines.get(i));
                if (here.isEmpty() && i + 1 < lines.size()) {
                    here = datesIn(lines.get(i + 1));
                }
                if (!here.isEmpty()) {
                    deadline = here.get(0);
                    confident = true;
                }
            }
        }
        if (deadline == null) {
            List<LocalDate> all = datesIn(text);
            if (!all.isEmpty()) {
                deadline = all.stream().max(Comparator.naturalOrder()).orElse(null);
            }
        }
        draft.setDeadline(deadline);
        found.put("deadline", confident);

        String eligibility = eligibilitySection(lines);
        draft.setEligibilityNotes(eligibility);
        found.put("eligibility", !eligibility.isEmpty());

        String scope = eligibility.isEmpty() ? text : eligibility;

        draft.setLevels(levelsIn(scope));
        found.put("levels", !draft.getLevels().isEmpty());

        draft.setDepartments(departmentsIn(eligibility));
        found.put("departments", !draft.getDepartments().isEmpty());

        BigDecimal cgpa = cgpaIn(text);
        draft.setMinCgpa(cgpa);
        found.put("minCgpa", cgpa != null);

        Set<String> skills = detectSkills(text);
        draft.setRequiredSkills(skills);
        draft.setTags(skills.stream().limit(5).collect(Collectors.toCollection(LinkedHashSet::new)));
        found.put("requiredSkills", !skills.isEmpty());

        Matcher u = URL.matcher(text);
        if (u.find()) {
            draft.setApplyUrl(u.group().replaceAll("[.,;]+$", ""));
        }
        found.put("applyUrl", draft.getApplyUrl() != null);
        for (String l : lines) {
            Matcher m = LOCATION.matcher(l);
            if (m.matches()) {
                draft.setLocation(m.group(1).strip());
                break;
            }
        }

        draft.setDescription(text.strip());

        List<String> warnings = draft.getWarnings();
        if (text.strip().length() < 40) {
            warnings.add("Very little text was recognised. A sharper, straighter image usually helps.");
        }
        if (titleIndex < 0) {
            warnings.add("No title was found. Please add one.");
        }
        if (deadline == null) {
            warnings.add("No closing date was found. Check the notice and add it.");
        } else if (!confident) {
            warnings.add("The closing date was inferred from a date in the text. Please confirm it.");
        }
        if (org.isEmpty()) {
            warnings.add("The organisation could not be identified.");
        }
        return draft;
    }

    public static String normalizeDigits(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            int idx = BN_DIGITS.indexOf(c);
            sb.append(idx >= 0 ? (char) ('0' + idx) : c);
        }
        return sb.toString();
    }

    public Set<String> detectSkills(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        Set<String> out = new LinkedHashSet<>();
        for (var e : SKILLS.entrySet()) {
            Pattern p = Pattern.compile("(?<![\\w+#.])" + Pattern.quote(e.getKey()) + "(?![\\w+#])");
            if (p.matcher(lower).find()) {
                out.add(e.getValue());
            }
        }
        if (out.contains("Spring Boot")) {
            out.remove("Spring");
        }
        return out;
    }

    private List<LocalDate> datesIn(String s) {
        Set<LocalDate> out = new LinkedHashSet<>();

        Matcher m = DMY_NUMERIC.matcher(s);
        while (m.find()) {
            int a = Integer.parseInt(m.group(1));
            int b = Integer.parseInt(m.group(2));
            int y = Integer.parseInt(m.group(3));
            add(out, y, b > 12 ? a : b, b > 12 ? b : a);
        }
        m = ISO_DATE.matcher(s);
        while (m.find()) {
            add(out, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
        }
        m = D_MONTH_Y.matcher(s);
        while (m.find()) {
            add(out, Integer.parseInt(m.group(3)), month(m.group(2)), Integer.parseInt(m.group(1)));
        }
        m = MONTH_D_Y.matcher(s);
        while (m.find()) {
            add(out, Integer.parseInt(m.group(3)), month(m.group(1)), Integer.parseInt(m.group(2)));
        }
        return new ArrayList<>(out);
    }

    private static int month(String name) {
        return MONTHS.getOrDefault(name.toLowerCase(Locale.ROOT), 0);
    }

    private static void add(Set<LocalDate> out, int year, int month, int day) {
        try {
            if (year >= 2000 && year <= 2100) {
                out.add(LocalDate.of(year, month, day));
            }
        } catch (DateTimeException ignored) {
        }
    }

    private String eligibilitySection(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            Matcher h = ELIGIBILITY_HEADING.matcher(lines.get(i));
            if (!h.matches() || lines.get(i).length() > 140) {
                continue;
            }
            List<String> body = new ArrayList<>();
            String inline = h.group(2).strip();
            if (!inline.isEmpty()) {
                body.add(BULLET.matcher(inline).replaceFirst(""));
            }
            int blanks = 0;
            for (int j = i + 1; j < lines.size() && body.size() < 12; j++) {
                String l = lines.get(j);
                if (l.isEmpty()) {
                    if (++blanks >= 2) {
                        break;
                    }
                    continue;
                }
                blanks = 0;
                if (OTHER_HEADING.matcher(l).matches() && l.length() < 60) {
                    break;
                }
                body.add(BULLET.matcher(l).replaceFirst(""));
            }
            if (!body.isEmpty()) {
                return String.join("\n", body);
            }
        }
        return "";
    }

    private Set<String> levelsIn(String scope) {
        String t = scope.toLowerCase(Locale.ROOT);
        Set<String> out = new LinkedHashSet<>();

        boolean masters = Pattern.compile("\\b(?:masters?|m\\.?sc|mba|post-?graduate)\\b").matcher(t).find()
                || t.contains("স্নাতকোত্তর") || t.contains("মাস্টার");
        String withoutMasters = t.replace("স্নাতকোত্তর", " ");
        boolean undergrad = Pattern.compile("\\b(?:undergraduate|bachelor'?s?|b\\.?sc|bba)\\b").matcher(t).find()
                || withoutMasters.contains("স্নাতক");
        boolean doctoral = Pattern.compile("\\b(?:ph\\.?d|doctoral|doctorate)\\b").matcher(t).find()
                || t.contains("পিএইচডি") || t.contains("ডক্টরাল");
        boolean hsc = Pattern.compile("\\b(?:hsc|higher\\s+secondary|a-levels?)\\b").matcher(t).find()
                || t.contains("উচ্চ মাধ্যমিক") || t.contains("উচ্চমাধ্যমিক") || t.contains("এইচএসসি");

        if (hsc) out.add(EducationLevel.HIGHER_SECONDARY.name());
        if (undergrad) out.add(EducationLevel.UNDERGRADUATE.name());
        if (masters) out.add(EducationLevel.MASTERS.name());
        if (doctoral) out.add(EducationLevel.DOCTORAL.name());
        return out;
    }

    private Set<String> departmentsIn(String eligibility) {
        Set<String> out = new LinkedHashSet<>();
        if (eligibility.isEmpty()) {
            return out;
        }
        DEPARTMENTS.forEach((name, p) -> {
            if (p.matcher(eligibility).find()) {
                out.add(name);
            }
        });
        return out;
    }

    private BigDecimal cgpaIn(String text) {
        Matcher m = CGPA.matcher(text);
        while (m.find()) {
            BigDecimal v = new BigDecimal(m.group(1));
            if (v.compareTo(BigDecimal.ONE) >= 0 && v.compareTo(new BigDecimal("5")) <= 0) {
                return v.setScale(2, RoundingMode.HALF_UP);
            }
        }
        return null;
    }
}
