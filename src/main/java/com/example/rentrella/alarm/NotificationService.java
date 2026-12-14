package com.example.rentrella.alarm;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.repository.RentalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.example.rentrella.auth.security.Sha256Hash;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository notifications;
    private final RentalRepository rentals;
    private final PushTokenRepository pushTokens;
    private final PushDeliveryRepository pushDeliveries;

    @Transactional
    public void create(User user, String type, String message, String eventKey) {
        create(user, null, type, message, eventKey);
    }

    @Transactional
    public void create(User user, Rental rental, String type, String message, String eventKey) {
        if (!notifications.existsByEventKey(eventKey)) {
            Notification notification = notifications.save(new Notification(user, rental, type, message, eventKey));
            if (user.isNotificationEnabled()) {
                pushDeliveries.saveAll(pushTokens.findByUserId(user.getId()).stream()
                        .map(token -> new PushDelivery(notification, token.getToken(), Sha256Hash.value(token.getToken())))
                        .toList());
            }
        }
    }

    @Transactional(readOnly = true)
    public List<AlarmResponse> forUser(Long userId) {
        return notifications.findByUserIdAndDeletedFalseOrderByCreatedAtDesc(userId).stream()
                .map(n -> AlarmResponse.of(n, rentalFor(n))).toList();
    }

    @Transactional
    public void markRead(Long userId, Long notificationId) {
        Notification notification = notifications.findByIdAndUserIdAndDeletedFalse(notificationId, userId)
                .orElseThrow(() -> new IllegalArgumentException("알림을 찾을 수 없습니다."));
        notification.markRead();
    }

    @Transactional
    public void markAllRead(Long userId) {
        notifications.findByUserIdAndReadFalseAndDeletedFalse(userId).forEach(Notification::markRead);
    }

    @Transactional
    public void deleteRead(Long userId) {
        notifications.findByUserIdAndReadTrueAndDeletedFalse(userId).forEach(Notification::deleteIfRead);
    }

    private Rental rentalFor(Notification notification) {
        if (!"OVERDUE".equals(notification.getType()) && !"RETURNED".equals(notification.getType())) return null;
        if (notification.getRental() != null) return notification.getRental();
        // Older overdue notifications only contain the rental ID in their event key.
        String key = notification.getEventKey();
        String id = key != null && key.startsWith("overdue:") ? key.substring("overdue:".length())
                : key != null && key.startsWith("overdue-manual:")
                ? key.substring("overdue-manual:".length()).split(":", 2)[0] : null;
        if (id == null) return null;
        try {
            return rentals.findById(Long.parseLong(id))
                    .filter(rental -> rental.getUser() != null && notification.getUser() != null
                            && java.util.Objects.equals(rental.getUser().getId(), notification.getUser().getId()))
                    .orElse(null);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @Scheduled(fixedDelayString = "${app.notifications.overdue-check-ms:3600000}")
    @Transactional
    public void createOverdueReminders() {
        for (Rental rental : rentals.findByReturnedAtIsNullAndRentedAtBefore(LocalDateTime.now().minusWeeks(1))) {
            if (rental.getUser().isNotificationEnabled()) {
                create(rental.getUser(), rental, "OVERDUE", "우산 대여 후 1주일이 지났습니다. 반납해 주세요.",
                        "overdue:" + rental.getId());
            }
        }
    }
}
