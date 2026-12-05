package com.sujog.web;

import com.sujog.domain.ModerationStatus;
import com.sujog.dto.Dtos.OpportunityView;
import com.sujog.dto.Dtos.PageView;
import com.sujog.dto.Dtos.TransitionRequest;
import com.sujog.security.AuthUser;
import com.sujog.service.ModerationService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/moderation")
@PreAuthorize("hasAnyRole('MODERATOR','ADMIN')")
public class ModerationController {

    private final ModerationService moderation;

    public ModerationController(ModerationService moderation) {
        this.moderation = moderation;
    }

    @GetMapping
    public PageView<OpportunityView> queue(@RequestParam(defaultValue = "SUBMITTED") ModerationStatus status,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return moderation.queue(status, page, size);
    }

    @PostMapping("/{id}/transition")
    public OpportunityView transition(@PathVariable Long id, @Valid @RequestBody TransitionRequest req,
                                      @AuthenticationPrincipal AuthUser actor) {
        return moderation.transition(id, req.action(), actor);
    }
}
