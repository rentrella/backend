package com.example.rentrella.alarm;

import com.example.rentrella.umbrella.entity.Rental;
import java.time.LocalDateTime;

public record AlarmResponse(
        Long id,
        String type,
        String message,
        LocalDateTime createdAt,
        boolean read,
        LocalDateTime rentedAt,
        Long deviceId,
        LocalDateTime dueAt,
        LocalDateTime returnedAt
) {
    public static AlarmResponse of(Notification notification, Rental rental) {
        boolean rentalAlarm = "OVERDUE".equals(notification.getType()) || "RETURNED".equals(notification.getType());
        if (!rentalAlarm || rental == null) {
            return new AlarmResponse(notification.getId(), notification.getType(), notification.getMessage(),
                    notification.getCreatedAt(), notification.isRead(), null, null, null, null);
        }
        LocalDateTime rentedAt = rental.getRentedAt();
        return new AlarmResponse(notification.getId(), notification.getType(), notification.getMessage(),
                notification.getCreatedAt(), notification.isRead(), rentedAt,
                rental.getUmbrella() == null ? null : rental.getUmbrella().getDeviceId(),
                rentedAt == null ? null : rentedAt.plusDays(7), rental.getReturnedAt());
    }
}
