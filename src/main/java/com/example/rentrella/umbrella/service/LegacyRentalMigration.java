package com.example.rentrella.umbrella.service;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.Device;
import com.example.rentrella.device.repository.DeviceRepository;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.RentalLog;
import com.example.rentrella.umbrella.entity.RentalStatus;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.RentalLogRepository;
import com.example.rentrella.umbrella.repository.RentalRepository;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class LegacyRentalMigration implements ApplicationRunner {
    private final DeviceRepository devices;
    private final UmbrellaRepository umbrellas;
    private final RentalLogRepository legacyLogs;
    private final RentalRepository rentals;
    private final UserRepository users;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (Device device : devices.findAll()) {
            if (umbrellas.findByDeviceId(device.getDeviceId()).isEmpty()) {
                UmbrellaStatus status = device.isBorrowed() ? UmbrellaStatus.RENTED
                        : device.isLocked() ? UmbrellaStatus.LOCKED : UmbrellaStatus.AVAILABLE;
                umbrellas.save(new Umbrella(device.getDeviceId(), status));
            }
        }

        // The legacy event log is imported only once into an empty rentals table.
        if (rentals.count() != 0 || legacyLogs.count() == 0) return;
        List<RentalLog> events = legacyLogs.findAllByOrderByLogIdDesc();
        Collections.reverse(events);
        Map<Long, Rental> activeByUser = new HashMap<>();
        for (RentalLog event : events) {
            if (event.getUserId() == null || event.getDeviceId() == null) continue;
            LocalDateTime time = event.getCreatedAt() == null ? LocalDateTime.now() : event.getCreatedAt();
            if (event.getStatus() == RentalStatus.BORROW) {
                User user = users.findById(event.getUserId()).orElse(null);
                Umbrella umbrella = umbrellas.findByDeviceId(event.getDeviceId()).orElse(null);
                if (user == null || umbrella == null) continue;
                Rental previous = activeByUser.remove(user.getId());
                if (previous != null) previous.completeAt(time);
                activeByUser.put(user.getId(), rentals.save(new Rental(user, umbrella, time)));
            } else if (event.getStatus() == RentalStatus.RETURN) {
                Rental active = activeByUser.get(event.getUserId());
                if (active != null && active.getUmbrella().getDeviceId().equals(event.getDeviceId())) {
                    active.completeAt(time);
                    activeByUser.remove(event.getUserId());
                }
            }
        }
        for (Rental active : activeByUser.values()) {
            active.getUser().borrowUmbrella();
            active.getUmbrella().rent();
        }
    }
}
