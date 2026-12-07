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
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository notifications;
    private final RentalRepository rentals;
    private final PushTokenRepository pushTokens;
    private final PushDeliveryRepository pushDeliveries;

    @Transactional
    public void create(User user, String type, String message, String eventKey) {
        if (!notifications.existsByEventKey(eventKey)) {
            Notification notification = notifications.save(new Notification(user, type, message, eventKey));
            if (user.isNotificationEnabled()) {
                pushDeliveries.saveAll(pushTokens.findByUserId(user.getId()).stream()
                        .map(token -> new PushDelivery(notification, token.getToken(), Sha256Hash.value(token.getToken())))
                        .toList());
            }
        }
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> forUser(Long userId) {
        return notifications.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(n -> Map.<String, Object>of("id", n.getId(), "type", n.getType(),
                        "message", n.getMessage(), "createdAt", n.getCreatedAt())).toList();
    }

    @Scheduled(fixedDelayString = "${app.notifications.overdue-check-ms:3600000}")
    @Transactional
    public void createOverdueReminders() {
        for (Rental rental : rentals.findByReturnedAtIsNullAndRentedAtBefore(LocalDateTime.now().minusWeeks(1))) {
            if (rental.getUser().isNotificationEnabled()) {
                create(rental.getUser(), "OVERDUE", "우산 대여 후 1주일이 지났습니다. 반납해 주세요.",
                        "overdue:" + rental.getId());
            }
        }
    }
}
