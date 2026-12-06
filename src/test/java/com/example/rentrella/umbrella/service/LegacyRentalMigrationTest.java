package com.example.rentrella.umbrella.service;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.Device;
import com.example.rentrella.device.repository.DeviceRepository;
import com.example.rentrella.umbrella.entity.RentalLog;
import com.example.rentrella.umbrella.entity.RentalStatus;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.RentalLogRepository;
import com.example.rentrella.umbrella.repository.RentalRepository;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.util.ReflectionTestUtils;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(LegacyRentalMigration.class)
class LegacyRentalMigrationTest {
    @Autowired LegacyRentalMigration migration;
    @Autowired DeviceRepository devices;
    @Autowired UmbrellaRepository umbrellas;
    @Autowired RentalLogRepository logs;
    @Autowired RentalRepository rentals;
    @Autowired UserRepository users;

    @Test
    void 기존_기기와_대여_로그를_한번만_옮긴다() {
        User user = users.save(User.builder().email("s123@gsm.hs.kr").name("학생").build());
        Device device = new Device();
        ReflectionTestUtils.setField(device, "isBorrowed", true);
        device = devices.save(device);
        logs.save(new RentalLog(user.getId(), device.getDeviceId(), RentalStatus.BORROW));

        migration.run(null);
        migration.run(null);

        assertThat(umbrellas.findByDeviceId(device.getDeviceId())).isPresent()
                .get().extracting(u -> u.getStatus()).isEqualTo(UmbrellaStatus.RENTED);
        assertThat(rentals.countByUserId(user.getId())).isEqualTo(1);
        assertThat(rentals.findByUserIdAndReturnedAtIsNull(user.getId())).isPresent();
        assertThat(user.isHasBorrowedUmbrella()).isTrue();
    }
}
