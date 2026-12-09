package com.example.rentrella.alarm;

import com.example.rentrella.umbrella.entity.Rental;
import java.time.LocalDateTime;

public sealed interface AlarmResponse permits AlarmResponse.Common, AlarmResponse.RentalDetails {
    record Common(Long id, String type, String message, LocalDateTime createdAt, boolean read)
            implements AlarmResponse {}

    record RentalDetails(Long id, String type, String message, LocalDateTime createdAt, boolean read,
                         LocalDateTime rentedAt, Long deviceId, LocalDateTime dueAt, LocalDateTime returnedAt)
            implements AlarmResponse {}

    static AlarmResponse of(Notification notification, Rental rental) {
        boolean rentalAlarm = "OVERDUE".equals(notification.getType()) || "RETURNED".equals(notification.getType());
        if (!rentalAlarm) {
            return new Common(notification.getId(), notification.getType(), notification.getMessage(),
                    notification.getCreatedAt(), notification.isRead());
        }
        LocalDateTime rentedAt = rental == null ? null : rental.getRentedAt();
        return new RentalDetails(notification.getId(), notification.getType(), notification.getMessage(),
                notification.getCreatedAt(), notification.isRead(), rentedAt,
                rental == null || rental.getUmbrella() == null ? null : rental.getUmbrella().getDeviceId(),
                rentedAt == null ? null : rentedAt.plusDays(7),
                rental == null ? null : rental.getReturnedAt());
    }
}
