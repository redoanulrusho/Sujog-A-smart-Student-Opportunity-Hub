package com.sujog.event;

import com.sujog.domain.ModerationStatus;
import com.sujog.domain.NotificationType;
import com.sujog.domain.Opportunity;
import com.sujog.domain.Role;
import com.sujog.repository.OpportunityRepository;
import com.sujog.repository.UserRepository;
import com.sujog.service.NotificationService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Set;

@Component
class ModerationNotificationListener {

    private final OpportunityRepository opportunities;
    private final UserRepository users;
    private final NotificationService notifications;

    ModerationNotificationListener(OpportunityRepository opportunities, UserRepository users,
                                   NotificationService notifications) {
        this.opportunities = opportunities;
        this.users = users;
        this.notifications = notifications;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onSubmitted(OpportunitySubmitted event) {
        Opportunity o = opportunities.findById(event.opportunityId()).orElse(null);
        if (o == null) {
            return;
        }
        users.findByRoleInAndEnabledTrue(Set.of(Role.MODERATOR, Role.ADMIN)).stream()
                .filter(m -> !m.getId().equals(event.submitterId()))
                .forEach(m -> notifications.notify(m.getId(), NotificationType.MODERATION,
                        "New submission to review",
                        o.getTitle() + " from " + o.getOrganization(),
                        "/moderation",
                        "submitted:" + o.getId()));
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onStatusChanged(OpportunityStatusChanged event) {
        Opportunity o = opportunities.findById(event.opportunityId()).orElse(null);
        if (o == null || o.getCreatedBy() == null) {
            return;
        }
        Long owner = o.getCreatedBy().getId();
        if (owner.equals(event.actorId())) {
            return;
        }
        String title = switch (event.to()) {
            case VERIFIED -> "Your submission was verified";
            case PUBLISHED -> "Your submission is now live";
            case EXPIRED -> event.from() == ModerationStatus.PUBLISHED
                    ? "Your listing has closed" : "Your submission was not accepted";
            case SUBMITTED -> "Your submission is waiting for review";
        };
        notifications.notify(owner, NotificationType.MODERATION, title, o.getTitle(),
                "/opportunities/" + o.getId(), "status:" + o.getId() + ":" + event.to());
    }
}
