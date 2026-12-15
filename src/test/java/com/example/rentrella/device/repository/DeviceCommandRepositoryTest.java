package com.example.rentrella.device.repository;

import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class DeviceCommandRepositoryTest {

    @Autowired
    private DeviceCommandRepository deviceCommandRepository;

    @Test
    void 가장_먼저_생성된_PENDING_명령을_조회한다() {
        deviceCommandRepository.save(new DeviceCommand(1L, CommandStatus.DONE));
        DeviceCommand oldest = deviceCommandRepository.save(new DeviceCommand(1L, CommandStatus.PENDING));
        deviceCommandRepository.save(new DeviceCommand(1L, CommandStatus.PENDING));

        assertThat(deviceCommandRepository.findNextDeliverable(1L, LocalDateTime.now()))
                .isPresent()
                .get()
                .extracting(DeviceCommand::getId)
                .isEqualTo(oldest.getId());
    }

    @Test
    void PENDING_명령이_없으면_빈_값을_반환한다() {
        deviceCommandRepository.save(new DeviceCommand(2L, CommandStatus.DONE));

        assertThat(deviceCommandRepository.findNextDeliverable(2L, LocalDateTime.now()))
                .isEmpty();
    }

    @Test
    void 예약된_명령은_시각이_되어야_조회된다() {
        LocalDateTime closeAt = LocalDateTime.of(2026, 12, 15, 10, 1);
        DeviceCommand close = deviceCommandRepository.save(DeviceCommand.closeAt(3L, closeAt));

        assertThat(deviceCommandRepository.findNextDeliverable(3L, closeAt.minusSeconds(1))).isEmpty();
        assertThat(deviceCommandRepository.findNextDeliverable(3L, closeAt)).contains(close);
    }

    @Test
    void 예약된_명령이_있어도_바로_전달할_명령을_먼저_조회한다() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 15, 10, 0);
        deviceCommandRepository.save(DeviceCommand.closeAt(4L, now.plusMinutes(1)));
        DeviceCommand open = deviceCommandRepository.save(new DeviceCommand(4L, CommandType.OPEN, CommandStatus.PENDING));

        assertThat(deviceCommandRepository.findNextDeliverable(4L, now)).contains(open);
    }
}
