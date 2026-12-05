package com.sujog.ingestion;

import java.util.LinkedHashSet;
import java.util.Set;

public abstract class IngestionTemplate<I> {

    private static final int MAX_TITLE = 300;
    private static final int MAX_DESCRIPTION = 8000;

    public final OpportunityDraft ingest(I input) {
        validate(input);
        RawContent raw = extract(input);
        OpportunityDraft draft = parse(raw);
        return finish(draft, raw);
    }

    protected void validate(I input) {
    }

    protected abstract RawContent extract(I input);

    protected abstract OpportunityDraft parse(RawContent raw);

    protected OpportunityDraft finish(OpportunityDraft draft, RawContent raw) {
        draft.setTitle(clip(draft.getTitle(), MAX_TITLE));
        draft.setOrganization(clip(draft.getOrganization(), 200));
        draft.setDescription(clip(draft.getDescription(), MAX_DESCRIPTION));
        draft.setEligibilityNotes(clip(draft.getEligibilityNotes(), MAX_DESCRIPTION));
        draft.setTags(tidy(draft.getTags()));
        draft.setRequiredSkills(tidy(draft.getRequiredSkills()));
        draft.setDepartments(tidy(draft.getDepartments()));
        draft.setRawText(clip(raw.text(), MAX_DESCRIPTION));
        return draft;
    }

    private static Set<String> tidy(Set<String> in) {
        Set<String> out = new LinkedHashSet<>();
        if (in != null) {
            in.stream().filter(s -> s != null && !s.isBlank()).map(String::trim).limit(20).forEach(out::add);
        }
        return out;
    }

    protected static String clip(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.strip();
        return t.length() <= max ? t : t.substring(0, max).stripTrailing();
    }
}
