package com.sujog.ingestion;

import com.sujog.adapter.github.GithubIssue;
import com.sujog.domain.OpportunityType;
import com.sujog.domain.SourceKind;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

@Component
public class GithubIssueIngestion extends IngestionTemplate<GithubIssue> {

    private static final int BODY_LIMIT = 3000;

    private final NoticeTextParser parser;

    public GithubIssueIngestion(NoticeTextParser parser) {
        this.parser = parser;
    }

    @Override
    protected RawContent extract(GithubIssue issue) {
        Map<String, String> hints = new LinkedHashMap<>();
        hints.put("id", String.valueOf(issue.id()));
        hints.put("number", String.valueOf(issue.number()));
        hints.put("repo", issue.repo());
        hints.put("title", issue.title() == null ? "" : issue.title());
        hints.put("url", issue.url() == null ? "" : issue.url());
        hints.put("language", issue.language() == null ? "" : issue.language());
        hints.put("labels", String.join(",", issue.labels()));
        String body = issue.body() == null ? "" : issue.body();
        return new RawContent(body.length() > BODY_LIMIT ? body.substring(0, BODY_LIMIT) : body, hints);
    }

    @Override
    protected OpportunityDraft parse(RawContent raw) {
        Map<String, String> h = raw.hints();
        OpportunityDraft draft = new OpportunityDraft();
        draft.setTitle(h.get("title"));
        draft.setOrganization(h.get("repo"));
        draft.setType(OpportunityType.OPEN_SOURCE);
        draft.setSource(SourceKind.GITHUB);
        draft.setExternalId("gh:" + h.get("id"));
        draft.setApplyUrl(h.get("url"));
        draft.setLocation("Remote");

        Set<String> tags = new LinkedHashSet<>();
        for (String label : h.get("labels").split(",")) {
            if (!label.isBlank()) {
                tags.add(label.trim());
            }
        }
        Set<String> skills = new LinkedHashSet<>();
        if (!h.get("language").isBlank()) {
            skills.add(h.get("language"));
            tags.add(h.get("language"));
        }
        skills.addAll(parser.detectSkills(raw.text()));
        draft.setTags(tags);
        draft.setRequiredSkills(skills);

        String body = raw.text().isBlank() ? "No description was provided on the issue." : raw.text();
        draft.setDescription("Issue #" + h.get("number") + " in " + h.get("repo") + "\n\n" + body);
        draft.setEligibilityNotes("Open to contributors of any level. Comment on the issue to let the maintainers know you are working on it.");
        draft.getDetected().put("title", true);
        draft.getDetected().put("applyUrl", true);
        return draft;
    }
}
