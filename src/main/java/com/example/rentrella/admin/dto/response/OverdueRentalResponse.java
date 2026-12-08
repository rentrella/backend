package com.example.rentrella.admin.dto.response;

import com.example.rentrella.umbrella.entity.Rental;
import java.time.Duration;
import java.time.LocalDateTime;

public record OverdueRentalResponse(Long rentalId, Long userId, String studentNumber,
                                    Long deviceId, LocalDateTime rentedAt, LocalDateTime overdueSince,
                                    long overdueMinutes, LocalDateTime reviewedAt, String reviewNote) {
    public static OverdueRentalResponse of(Rental rental, LocalDateTime now) {
        LocalDateTime overdueSince = rental.getRentedAt().plusWeeks(1);
        return new OverdueRentalResponse(rental.getId(), rental.getUser().getId(),
                rental.getUser().getStudentNumber(), rental.getUmbrella().getDeviceId(),
                rental.getRentedAt(), overdueSince, Duration.between(overdueSince, now).toMinutes(),
                rental.getOverdueReviewedAt(), rental.getOverdueNote());
    }
}
