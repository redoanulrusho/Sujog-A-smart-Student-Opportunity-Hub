package com.sujog.service;

import com.sujog.adapter.github.GithubClient;
import com.sujog.adapter.github.GithubIssue;
import com.sujog.domain.Opportunity;
import com.sujog.dto.Dtos.GithubImportRequest;
import com.sujog.dto.Dtos.ImportResult;
import com.sujog.dto.Dtos.OpportunityView;
import com.sujog.ingestion.GithubIssueIngestion;
import com.sujog.ingestion.OcrDocumentIngestion;
import com.sujog.ingestion.OpportunityDraft;
import com.sujog.ingestion.UploadedNotice;
import com.sujog.repository.OpportunityRepository;
import com.sujog.security.AuthUser;
import com.sujog.web.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class IngestionService {

    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 20;

    private final OcrDocumentIngestion ocrIngestion;
    private final GithubIssueIngestion githubIngestion;
    private final GithubClient github;
    private final OpportunityService opportunities;
    private final OpportunityRepository repository;
    private final ViewMapper views;

    public IngestionService(OcrDocumentIngestion ocrIngestion, GithubIssueIngestion githubIngestion,
                            GithubClient github, OpportunityService opportunities,
                            OpportunityRepository repository, ViewMapper views) {
        this.ocrIngestion = ocrIngestion;
        this.githubIngestion = githubIngestion;
        this.github = github;
        this.opportunities = opportunities;
        this.repository = repository;
        this.views = views;
    }

    public OpportunityDraft draftFromUpload(MultipartFile file) {
        try {
            return ocrIngestion.ingest(new UploadedNotice(file.getBytes(), file.getOriginalFilename(), file.getContentType()));
        } catch (IOException e) {
            throw ApiException.badRequest("The file could not be read");
        }
    }

    @Transactional
    public ImportResult importFromGithub(GithubImportRequest req, AuthUser user) {
        int limit = req.limit() == null ? DEFAULT_LIMIT : Math.min(Math.max(1, req.limit()), MAX_LIMIT);
        boolean hasRepo = req.repo() != null && !req.repo().isBlank();
        boolean hasLanguage = req.language() != null && !req.language().isBlank();
        if (hasRepo == hasLanguage) {
            throw ApiException.badRequest("Give either a repository or a language, not both");
        }
        List<GithubIssue> issues = hasRepo
                ? github.beginnerIssuesForRepo(req.repo(), limit)
                : github.beginnerIssuesByLanguage(req.language(), limit);

        List<OpportunityView> created = new ArrayList<>();
        int skipped = 0;
        for (GithubIssue issue : issues) {
            if (repository.existsByExternalId("gh:" + issue.id())) {
                skipped++;
                continue;
            }
            OpportunityDraft draft = githubIngestion.ingest(issue);
            Opportunity saved = opportunities.saveDraft(draft, user.id());
            created.add(views.opportunity(saved, null, null, false));
        }
        return new ImportResult(created, skipped);
    }
}
