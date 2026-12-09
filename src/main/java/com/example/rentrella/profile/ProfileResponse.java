package com.example.rentrella.profile;

import java.time.Instant;

public record ProfileResponse(
        String name,
        String email,
        long rentalCount,
        boolean hasRental,
        boolean notificationsEnabled,
        Integer grade,
        Integer classNumber,
        Integer number,
        Instant registeredAt
) {
}
