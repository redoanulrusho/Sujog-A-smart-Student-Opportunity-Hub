package com.sujog.service;

import com.sujog.domain.ApplicationStatus;
import com.sujog.domain.EducationLevel;
import com.sujog.domain.ModerationStatus;
import com.sujog.domain.Opportunity;
import com.sujog.domain.OpportunityType;
import com.sujog.domain.SavedOpportunity;
import com.sujog.domain.SourceKind;
import com.sujog.domain.StudentProfile;
import com.sujog.dto.Dtos.OpportunityRequest;
import com.sujog.dto.Dtos.OpportunityView;
import com.sujog.dto.Dtos.Overview;
import com.sujog.dto.Dtos.PageView;
import com.sujog.event.OpportunitySubmitted;
import com.sujog.ingestion.OpportunityDraft;
import com.sujog.repository.OpportunityRepository;
import com.sujog.repository.SavedOpportunityRepository;
import com.sujog.repository.UserRepository;
import com.sujog.security.AuthUser;
import com.sujog.web.error.ApiException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class OpportunityService {

    private static final int MAX_QUERY_TOKENS = 3;

    private final OpportunityRepository opportunities;
    private final SavedOpportunityRepository saved;
    private final UserRepository users;
    private final ProfileService profiles;
    private final ViewMapper views;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final SkillService skills;

    public OpportunityService(OpportunityRepository opportunities, SavedOpportunityRepository saved,
                              UserRepository users, ProfileService profiles, ViewMapper views,
                              ApplicationEventPublisher events, Clock clock, SkillService skills) {
        this.opportunities = opportunities;
        this.saved = saved;
        this.users = users;
        this.profiles = profiles;
        this.views = views;
        this.events = events;
        this.clock = clock;
        this.skills = skills;
    }

    @Transactional(readOnly = true)
    public PageView<OpportunityView> search(String q, OpportunityType type, int page, int size, AuthUser user) {
        String query = q == null || q.isBlank() ? null : q.strip();
        if (query != null && query.length() > 100) {
            query = query.substring(0, 100);
        }
        List<String> tokens = tokens(query);
        Page<Opportunity> result = opportunities.search(
                query,
                pattern(tokens, 0), pattern(tokens, 1), pattern(tokens, 2),
                type == null ? null : type.name(),
                LocalDate.now(clock),
                PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50)));

        StudentProfile profile = user == null ? null : profiles.find(user.id()).orElse(null);
        Map<Long, ApplicationStatus> savedStatus = savedStatuses(user, result.getContent());

        List<OpportunityView> content = result.getContent().stream()
                .map(o -> views.opportunity(o, profile, savedStatus.get(o.getId()), true))
                .toList();
        return new PageView<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public OpportunityView get(Long id, AuthUser user) {
        Opportunity o = opportunities.findById(id).orElseThrow(() -> ApiException.notFound("Opportunity"));
        if (o.getStatus() != ModerationStatus.PUBLISHED && !canSeeUnpublished(o, user)) {
            throw ApiException.notFound("Opportunity");
        }
        StudentProfile profile = user == null ? null : profiles.find(user.id()).orElse(null);
        ApplicationStatus status = user == null ? null
                : saved.findByUserIdAndOpportunityId(user.id(), id).map(SavedOpportunity::getStatus).orElse(null);
        return views.opportunity(o, profile, status, true);
    }

    @Transactional(readOnly = true)
    public List<OpportunityView> closingSoon(int limit) {
        LocalDate today = LocalDate.now(clock);
        return opportunities.findByStatusAndDeadlineBetweenOrderByDeadlineAsc(
                        ModerationStatus.PUBLISHED, today, today.plusDays(30),
                        PageRequest.of(0, Math.min(Math.max(1, limit), 12)))
                .stream().map(o -> views.opportunity(o, null, null, false)).toList();
    }

    @Transactional(readOnly = true)
    public List<OpportunityView> mine(AuthUser user) {
        return opportunities.findByCreatedByIdOrderByCreatedAtDesc(user.id()).stream()
                .map(o -> views.opportunity(o, null, null, false)).toList();
    }

    @Transactional(readOnly = true)
    public Overview overview() {
        LocalDate today = LocalDate.now(clock);
        Map<OpportunityType, Long> byType = new EnumMap<>(OpportunityType.class);
        for (OpportunityType t : OpportunityType.values()) {
            byType.put(t, 0L);
        }
        long open = 0;
        for (Object[] row : opportunities.countOpenByType(ModerationStatus.PUBLISHED, today)) {
            long n = (Long) row[1];
            byType.put((OpportunityType) row[0], n);
            open += n;
        }
        long week = opportunities.findByStatusAndDeadlineBetweenOrderByDeadlineAsc(
                ModerationStatus.PUBLISHED, today, today.plusDays(7), PageRequest.of(0, 500)).size();
        return new Overview(open, week, byType);
    }

    @Transactional
    public OpportunityView create(OpportunityRequest req, AuthUser user) {
        Opportunity o = new Opportunity();
        apply(o, req);
        SourceKind source = req.source() == SourceKind.OCR ? SourceKind.OCR : SourceKind.MANUAL;
        o.setSource(source);
        o.setStatus(ModerationStatus.SUBMITTED);
        o.setCreatedBy(users.getReferenceById(user.id()));
        skills.link(o);
        opportunities.save(o);
        events.publishEvent(new OpportunitySubmitted(o.getId(), user.id()));
        return views.opportunity(o, null, null, false);
    }

    @Transactional
    public OpportunityView update(Long id, OpportunityRequest req, AuthUser user) {
        Opportunity o = opportunities.findById(id).orElseThrow(() -> ApiException.notFound("Opportunity"));
        boolean owner = o.getCreatedBy() != null && o.getCreatedBy().getId().equals(user.id());
        boolean allowed = user.role().canModerate()
                ? o.getStatus() != ModerationStatus.EXPIRED
                : owner && o.getStatus() == ModerationStatus.SUBMITTED;
        if (!allowed) {
            throw ApiException.forbidden("This listing can no longer be edited by you");
        }
        apply(o, req);
        skills.link(o);
        return views.opportunity(opportunities.save(o), null, null, false);
    }

    @Transactional
    public void delete(Long id, AuthUser user) {
        Opportunity o = opportunities.findById(id).orElseThrow(() -> ApiException.notFound("Opportunity"));
        boolean owner = o.getCreatedBy() != null && o.getCreatedBy().getId().equals(user.id());
        boolean allowed = user.role().canModerate() || (owner && o.getStatus() == ModerationStatus.SUBMITTED);
        if (!allowed) {
            throw ApiException.forbidden("Only a moderator can delete a listing after it has been reviewed");
        }
        o.getSkillCatalog().clear();
        opportunities.delete(o);
    }

    @Transactional
    public Opportunity saveDraft(OpportunityDraft d, Long creatorId) {
        Opportunity o = new Opportunity();
        o.setTitle(d.getTitle());
        o.setOrganization(d.getOrganization().isBlank() ? "Unknown" : d.getOrganization());
        o.setType(d.getType());
        o.setDescription(d.getDescription());
        o.setApplyUrl(d.getApplyUrl());
        o.setLocation(d.getLocation());
        o.setDeadline(d.getDeadline());
        o.setTags(new LinkedHashSet<>(d.getTags()));
        o.setLevels(new LinkedHashSet<>(d.getLevels()));
        o.setDepartments(new LinkedHashSet<>(d.getDepartments()));
        o.setRequiredSkills(new LinkedHashSet<>(d.getRequiredSkills()));
        o.setMinCgpa(d.getMinCgpa());
        o.setEligibilityNotes(d.getEligibilityNotes());
        o.setSource(d.getSource());
        o.setExternalId(d.getExternalId());
        o.setStatus(ModerationStatus.SUBMITTED);
        o.setCreatedBy(users.getReferenceById(creatorId));
        skills.link(o);
        opportunities.save(o);
        events.publishEvent(new OpportunitySubmitted(o.getId(), creatorId));
        return o;
    }

    private void apply(Opportunity o, OpportunityRequest req) {
        if (req.deadline() != null && req.deadline().isBefore(LocalDate.now(clock))) {
            throw ApiException.badRequest("The closing date has already passed");
        }
        String url = blankToNull(req.applyUrl());
        if (url != null && !url.matches("(?i)^https?://\\S+$")) {
            throw ApiException.badRequest("The apply link must start with http:// or https://");
        }
        Set<String> levels = cleaned(req.levels());
        for (String level : levels) {
            try {
                EducationLevel.valueOf(level);
            } catch (IllegalArgumentException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown level of study: " + level);
            }
        }
        o.setTitle(req.title().trim());
        o.setOrganization(req.organization().trim());
        o.setType(req.type());
        o.setDescription(req.description() == null ? "" : req.description().trim());
        o.setApplyUrl(url);
        o.setLocation(blankToNull(req.location()));
        o.setDeadline(req.deadline());
        o.setTags(cleaned(req.tags()));
        o.setLevels(levels);
        o.setDepartments(cleaned(req.departments()));
        o.setRequiredSkills(cleaned(req.requiredSkills()));
        o.setMinCgpa(req.minCgpa());
        o.setEligibilityNotes(req.eligibilityNotes() == null ? "" : req.eligibilityNotes().trim());
    }

    private boolean canSeeUnpublished(Opportunity o, AuthUser user) {
        if (user == null) {
            return false;
        }
        boolean owner = o.getCreatedBy() != null && o.getCreatedBy().getId().equals(user.id());
        return owner || user.role().canModerate();
    }

    private Map<Long, ApplicationStatus> savedStatuses(AuthUser user, List<Opportunity> list) {
        if (user == null || list.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = list.stream().map(Opportunity::getId).toList();
        return saved.findByUserIdAndOpportunityIdIn(user.id(), ids).stream()
                .collect(Collectors.toMap(s -> s.getOpportunity().getId(), SavedOpportunity::getStatus));
    }

    private static List<String> tokens(String query) {
        if (query == null) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String t : query.toLowerCase(Locale.ROOT).split("[\\s,;]+")) {
            if (!t.isBlank() && out.size() < MAX_QUERY_TOKENS) {
                out.add(t);
            }
        }
        return out;
    }

    private static String pattern(List<String> tokens, int i) {
        if (i >= tokens.size()) {
            return null;
        }
        String escaped = tokens.get(i).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private static Set<String> cleaned(Set<String> in) {
        if (in == null) {
            return new LinkedHashSet<>();
        }
        return in.stream().filter(s -> s != null && !s.isBlank()).map(String::trim)
                .limit(30).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
