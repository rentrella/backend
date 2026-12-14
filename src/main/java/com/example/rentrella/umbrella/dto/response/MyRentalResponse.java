package com.example.rentrella.umbrella.dto.response;

import java.time.LocalDateTime;

public record MyRentalResponse(
        boolean hasRental,
        Long rentalId,
        Long deviceId,
        MyUmbrellaStatus status,
        LocalDateTime rentedAt,
        LocalDateTime dueAt,
        boolean locked,
        LocalDateTime lockAvailableAt,
        String unavailableReason,
        long totalCount,
        long availableCount
) {}
