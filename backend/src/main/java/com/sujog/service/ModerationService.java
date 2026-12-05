package com.sujog.service;

import com.sujog.domain.ModerationStatus;
import com.sujog.domain.Opportunity;
import com.sujog.dto.Dtos.OpportunityView;
import com.sujog.dto.Dtos.PageView;
import com.sujog.event.OpportunityPublished;
import com.sujog.event.OpportunityStatusChanged;
import com.sujog.repository.OpportunityRepository;
import com.sujog.security.AuthUser;
import com.sujog.state.ModerationAction;
import com.sujog.state.ModerationState;
import com.sujog.state.ModerationStates;
import com.sujog.web.error.ApiException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

@Service
public class ModerationService {

    private final OpportunityRepository opportunities;
    private final ViewMapper views;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ModerationService(OpportunityRepository opportunities, ViewMapper views,
                             ApplicationEventPublisher events, Clock clock) {
        this.opportunities = opportunities;
        this.views = views;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageView<OpportunityView> queue(ModerationStatus status, int page, int size) {
        Page<Opportunity> result = opportunities.findByStatusOrderByCreatedAtDesc(
                status, PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50)));
        return new PageView<>(
                result.getContent().stream().map(o -> views.opportunity(o, null, null, false)).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public OpportunityView transition(Long id, ModerationAction action, AuthUser actor) {
        Opportunity o = opportunities.findById(id).orElseThrow(() -> ApiException.notFound("Opportunity"));
        apply(o, action, actor.id());
        return views.opportunity(o, null, null, false);
    }

    @Transactional
    public void expireBySystem(Long id) {
        opportunities.findById(id).ifPresent(o -> {
            if (ModerationStates.of(o.getStatus()).allowedActions().contains(ModerationAction.EXPIRE)) {
                apply(o, ModerationAction.EXPIRE, null);
            }
        });
    }

    private void apply(Opportunity o, ModerationAction action, Long actorId) {
        ModerationStatus from = o.getStatus();
        ModerationState next = ModerationStates.of(from).apply(action);

        if (next.status() == ModerationStatus.PUBLISHED) {
            LocalDate deadline = o.getDeadline();
            if (deadline != null && deadline.isBefore(LocalDate.now(clock))) {
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "The closing date has passed. Edit the deadline before publishing.");
            }
            o.setPublishedAt(Instant.now(clock));
        }
        o.setStatus(next.status());
        opportunities.save(o);

        events.publishEvent(new OpportunityStatusChanged(o.getId(), from, next.status(), actorId));
        if (next.status() == ModerationStatus.PUBLISHED) {
            events.publishEvent(new OpportunityPublished(o.getId()));
        }
    }
}
