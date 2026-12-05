package com.sujog.event;

import com.sujog.config.AppProperties;
import com.sujog.domain.ModerationStatus;
import com.sujog.domain.NotificationType;
import com.sujog.domain.Opportunity;
import com.sujog.domain.StudentProfile;
import com.sujog.match.MatchResult;
import com.sujog.match.MatchingService;
import com.sujog.repository.OpportunityRepository;
import com.sujog.repository.StudentProfileRepository;
import com.sujog.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class MatchNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(MatchNotificationListener.class);
    private static final int BATCH = 200;

    private final OpportunityRepository opportunities;
    private final StudentProfileRepository profiles;
    private final MatchingService matching;
    private final NotificationService notifications;
    private final int threshold;

    MatchNotificationListener(OpportunityRepository opportunities, StudentProfileRepository profiles,
                              MatchingService matching, NotificationService notifications, AppProperties props) {
        this.opportunities = opportunities;
        this.profiles = profiles;
        this.matching = matching;
        this.notifications = notifications;
        this.threshold = props.match().notifyThreshold();
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onPublished(OpportunityPublished event) {
        Opportunity o = opportunities.findById(event.opportunityId()).orElse(null);
        if (o == null || o.getStatus() != ModerationStatus.PUBLISHED) {
            return;
        }
        int sent = 0;
        int pageNo = 0;
        Page<StudentProfile> page;
        do {
            page = profiles.findAll(PageRequest.of(pageNo++, BATCH));
            for (StudentProfile p : page) {
                if (o.getCreatedBy() != null && o.getCreatedBy().getId().equals(p.getUserId())) {
                    continue;
                }
                MatchResult r = matching.evaluate(p, o);
                if (r.eligible() && r.score() >= threshold) {
                    boolean created = notifications.notify(p.getUserId(), NotificationType.MATCH,
                            r.score() + "% match: " + o.getTitle(),
                            o.getOrganization(),
                            "/opportunities/" + o.getId(),
                            "match:" + o.getId());
                    if (created) {
                        sent++;
                    }
                }
            }
        } while (page.hasNext());
        log.info("Match notifications for opportunity {}: {} sent", o.getId(), sent);
    }
}
