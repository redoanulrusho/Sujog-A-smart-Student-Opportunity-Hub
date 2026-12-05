package com.sujog.service;

import com.sujog.domain.Notification;
import com.sujog.domain.NotificationType;
import com.sujog.dto.Dtos.NotificationView;
import com.sujog.dto.Dtos.NotificationsResponse;
import com.sujog.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional
    public boolean notify(Long userId, NotificationType type, String title, String body, String link, String dedupeKey) {
        if (notifications.existsByUserIdAndDedupeKey(userId, dedupeKey)) {
            return false;
        }
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title.length() > 300 ? title.substring(0, 300) : title);
        n.setBody(body);
        n.setLink(link);
        n.setDedupeKey(dedupeKey);
        notifications.save(n);
        return true;
    }

    @Transactional(readOnly = true)
    public NotificationsResponse latest(Long userId) {
        var items = notifications.findTop30ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(n -> new NotificationView(n.getId(), n.getType(), n.getTitle(), n.getBody(),
                        n.getLink(), n.isRead(), n.getCreatedAt()))
                .toList();
        return new NotificationsResponse(items, notifications.countByUserIdAndReadFalse(userId));
    }

    @Transactional
    public void markRead(Long userId, Long id) {
        notifications.findById(id).filter(n -> n.getUserId().equals(userId)).ifPresent(n -> n.setRead(true));
    }

    @Transactional
    public void markAllRead(Long userId) {
        notifications.markAllRead(userId);
    }
}
