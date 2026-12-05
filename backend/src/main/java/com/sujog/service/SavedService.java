package com.sujog.service;

import com.sujog.domain.ApplicationStatus;
import com.sujog.domain.ModerationStatus;
import com.sujog.domain.Opportunity;
import com.sujog.domain.SavedOpportunity;
import com.sujog.domain.StudentProfile;
import com.sujog.dto.Dtos.SaveUpdateRequest;
import com.sujog.dto.Dtos.SavedView;
import com.sujog.repository.OpportunityRepository;
import com.sujog.repository.SavedOpportunityRepository;
import com.sujog.web.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SavedService {

    private final SavedOpportunityRepository saved;
    private final OpportunityRepository opportunities;
    private final ProfileService profiles;
    private final ViewMapper views;

    public SavedService(SavedOpportunityRepository saved, OpportunityRepository opportunities,
                        ProfileService profiles, ViewMapper views) {
        this.saved = saved;
        this.opportunities = opportunities;
        this.profiles = profiles;
        this.views = views;
    }

    @Transactional
    public List<SavedView> list(Long userId) {
        StudentProfile profile = profiles.load(userId);
        return saved.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(s -> toView(s, profile))
                .toList();
    }

    @Transactional
    public SavedView save(Long userId, Long opportunityId) {
        SavedOpportunity existing = saved.findByUserIdAndOpportunityId(userId, opportunityId).orElse(null);
        if (existing != null) {
            return toView(existing, profiles.load(userId));
        }
        Opportunity o = opportunities.findById(opportunityId)
                .filter(x -> x.getStatus() == ModerationStatus.PUBLISHED)
                .orElseThrow(() -> ApiException.notFound("Opportunity"));
        SavedOpportunity s = new SavedOpportunity();
        s.setUserId(userId);
        s.setOpportunity(o);
        s.setStatus(ApplicationStatus.SAVED);
        return toView(saved.save(s), profiles.load(userId));
    }

    @Transactional
    public SavedView update(Long userId, Long opportunityId, SaveUpdateRequest req) {
        SavedOpportunity s = saved.findByUserIdAndOpportunityId(userId, opportunityId)
                .orElseThrow(() -> ApiException.notFound("Saved item"));
        if (req.status() != null) {
            s.setStatus(req.status());
        }
        if (req.notes() != null) {
            s.setNotes(req.notes().isBlank() ? null : req.notes().trim());
        }
        return toView(saved.save(s), profiles.load(userId));
    }

    @Transactional
    public void remove(Long userId, Long opportunityId) {
        saved.deleteByUserIdAndOpportunityId(userId, opportunityId);
    }

    private SavedView toView(SavedOpportunity s, StudentProfile profile) {
        return new SavedView(s.getId(),
                views.opportunity(s.getOpportunity(), profile, s.getStatus(), true),
                s.getStatus(), s.getNotes(), s.getUpdatedAt());
    }
}
