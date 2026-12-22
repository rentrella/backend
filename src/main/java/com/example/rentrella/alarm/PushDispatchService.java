package com.example.rentrella.alarm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PushDispatchService {
    private final PushTokenRepository tokens;
    private final PushDeliveryRepository deliveries;
    private final PushGateway gateway;

    @Scheduled(fixedDelayString = "${app.push.retry-ms:10000}")
    @Transactional
    public void dispatchPending() {
        if (!gateway.available()) return;
        for (PushDelivery delivery : deliveries.findTop100ByStatusAndAttemptsLessThanOrderByIdAsc(PushDeliveryStatus.PENDING, 5)) {
            Notification notification = delivery.getNotification();
            boolean registered = tokens.findByTokenHash(delivery.getTokenHash())
                    .map(token -> token.getUser().getId().equals(notification.getUser().getId()))
                    .orElse(false);
            if (!registered || !notification.getUser().isNotificationEnabled()) {
                delivery.cancel();
                continue;
            }
            try {
                gateway.send(delivery.getToken(), notification.getType(), notification.getMessage(), notification.getInquiryId());
                delivery.sent();
            } catch (Exception exception) {
                delivery.failed(exception.getMessage());
                log.warn("Push delivery failed. deliveryId={}, attempt={}", delivery.getId(), delivery.getAttempts());
            }
        }
    }
}
