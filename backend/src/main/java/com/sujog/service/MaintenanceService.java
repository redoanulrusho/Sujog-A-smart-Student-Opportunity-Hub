package com.sujog.service;

import com.sujog.config.AppProperties;
import com.sujog.domain.ApplicationStatus;
import com.sujog.domain.ModerationStatus;
import com.sujog.domain.NotificationType;
import com.sujog.domain.Opportunity;
import com.sujog.domain.SavedOpportunity;
import com.sujog.repository.OpportunityRepository;
import com.sujog.repository.SavedOpportunityRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;

@Service
public class MaintenanceService {

    private static final Logger log = LoggerFactory.getLogger(MaintenanceService.class);

    public record Report(int expired, int reminders) {
    }

    private final OpportunityRepository opportunities;
    private final SavedOpportunityRepository saved;
    private final ModerationService moderation;
    private final NotificationService notifications;
    private final Clock clock;
    private final List<Integer> reminderDays;

    public MaintenanceService(OpportunityRepository opportunities, SavedOpportunityRepository saved,
                              ModerationService moderation, NotificationService notifications,
                              Clock clock, AppProperties props) {
        this.opportunities = opportunities;
        this.saved = saved;
        this.moderation = moderation;
        this.notifications = notifications;
        this.clock = clock;
        this.reminderDays = props.reminders().days();
    }

    @Scheduled(cron = "0 0 6 * * *", zone = "${sujog.zone:Asia/Dhaka}")
    public void scheduledRun() {
        Report r = runDaily();
        log.info("Daily maintenance finished: {} expired, {} reminders", r.expired(), r.reminders());
    }

    public Report runDaily() {
        return new Report(expireOverdue(), sendReminders());
    }

    int expireOverdue() {
        List<Opportunity> overdue = opportunities.findByStatusAndDeadlineBefore(
                ModerationStatus.PUBLISHED, LocalDate.now(clock));
        overdue.forEach(o -> moderation.expireBySystem(o.getId()));
        return overdue.size();
    }

    @Transactional(readOnly = true)
    public int sendReminders() {
        if (reminderDays.isEmpty()) {
            return 0;
        }
        LocalDate today = LocalDate.now(clock);
        int horizon = Collections.max(reminderDays);
        int sent = 0;
        for (SavedOpportunity s : saved.findDueForReminder(
                ModerationStatus.PUBLISHED, today, today.plusDays(horizon), ApplicationStatus.PENDING)) {
            Opportunity o = s.getOpportunity();
            long days = ChronoUnit.DAYS.between(today, o.getDeadline());
            if (!reminderDays.contains((int) days)) {
                continue;
            }
            String when = days == 0 ? "today" : days == 1 ? "tomorrow" : "in " + days + " days";
            boolean created = notifications.notify(s.getUserId(), NotificationType.REMINDER,
                    o.getTitle() + " closes " + when, o.getOrganization(),
                    "/opportunities/" + o.getId(), "deadline:" + o.getId() + ":" + days);
            if (created) {
                sent++;
            }
        }
        return sent;
    }
}
