package com.sujog.web;

import com.sujog.domain.OpportunityType;
import com.sujog.dto.Dtos.GithubImportRequest;
import com.sujog.dto.Dtos.ImportResult;
import com.sujog.dto.Dtos.OpportunityRequest;
import com.sujog.dto.Dtos.OpportunityView;
import com.sujog.dto.Dtos.PageView;
import com.sujog.ingestion.OpportunityDraft;
import com.sujog.security.AuthUser;
import com.sujog.service.IngestionService;
import com.sujog.service.OpportunityService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/opportunities")
public class OpportunityController {

    private static final String CONTRIBUTORS = "hasAnyRole('CONTRIBUTOR','MODERATOR','ADMIN')";

    private final OpportunityService opportunities;
    private final IngestionService ingestion;

    public OpportunityController(OpportunityService opportunities, IngestionService ingestion) {
        this.opportunities = opportunities;
        this.ingestion = ingestion;
    }

    @GetMapping
    public PageView<OpportunityView> search(@RequestParam(required = false) String q,
                                            @RequestParam(required = false) OpportunityType type,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "12") int size,
                                            @AuthenticationPrincipal AuthUser user) {
        return opportunities.search(q, type, page, size, user);
    }

    @GetMapping("/closing-soon")
    public List<OpportunityView> closingSoon(@RequestParam(defaultValue = "6") int limit) {
        return opportunities.closingSoon(limit);
    }

    @GetMapping("/mine")
    @PreAuthorize(CONTRIBUTORS)
    public List<OpportunityView> mine(@AuthenticationPrincipal AuthUser user) {
        return opportunities.mine(user);
    }

    @GetMapping("/{id:\\d+}")
    public OpportunityView get(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        return opportunities.get(id, user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CONTRIBUTORS)
    public OpportunityView create(@Valid @RequestBody OpportunityRequest req, @AuthenticationPrincipal AuthUser user) {
        return opportunities.create(req, user);
    }

    @PutMapping("/{id:\\d+}")
    @PreAuthorize(CONTRIBUTORS)
    public OpportunityView update(@PathVariable Long id, @Valid @RequestBody OpportunityRequest req,
                                  @AuthenticationPrincipal AuthUser user) {
        return opportunities.update(id, req, user);
    }

    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(CONTRIBUTORS)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        opportunities.delete(id, user);
    }

    @PostMapping(value = "/ocr", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CONTRIBUTORS)
    public OpportunityDraft ocr(@RequestParam("file") MultipartFile file) {
        return ingestion.draftFromUpload(file);
    }

    @PostMapping("/github/import")
    @PreAuthorize(CONTRIBUTORS)
    public ImportResult importFromGithub(@Valid @RequestBody GithubImportRequest req,
                                         @AuthenticationPrincipal AuthUser user) {
        return ingestion.importFromGithub(req, user);
    }
}
