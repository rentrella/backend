package com.example.rentrella.alarm;

import com.example.rentrella.umbrella.entity.Rental;
import java.time.LocalDateTime;

public sealed interface AlarmResponse permits AlarmResponse.Common, AlarmResponse.RentalDetails, AlarmResponse.InquiryDetails {
    record Common(Long id, String type, String message, LocalDateTime createdAt, boolean read)
            implements AlarmResponse {}

    record RentalDetails(Long id, String type, String message, LocalDateTime createdAt, boolean read,
                         LocalDateTime rentedAt, Long deviceId, LocalDateTime dueAt, LocalDateTime returnedAt)
            implements AlarmResponse {}

    record InquiryDetails(Long id, String type, String message, LocalDateTime createdAt, boolean read, Long inquiryId)
            implements AlarmResponse {}

    static AlarmResponse of(Notification notification, Rental rental) {
        if ("INQUIRY_ANSWERED".equals(notification.getType()) || "INQUIRY_COMPLETED".equals(notification.getType())) {
            return new InquiryDetails(notification.getId(), notification.getType(), notification.getMessage(),
                    notification.getCreatedAt(), notification.isRead(), notification.getInquiryId());
        }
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
