package com.example.rentrella.device;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.dto.PollResponse;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.device.service.DeviceService;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import com.example.rentrella.umbrella.service.UmbrellaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class AutoCloseFlowTest {

    private static final long DEVICE_ID = 77L;

    @Autowired UmbrellaService umbrellaService;
    @Autowired DeviceService deviceService;
    @Autowired DeviceCommandRepository commands;
    @Autowired UmbrellaRepository umbrellas;
    @Autowired UserRepository users;

    @Test
    void 대여_1분_뒤에_닫기_명령이_전달된다() {
        rentAndOpen();

        assertThat(deviceService.pollLatestCommand(DEVICE_ID)).isEqualTo(PollResponse.none());
        DeviceCommand close = commands.findNextDeliverable(DEVICE_ID, LocalDateTime.now().plusSeconds(61)).orElseThrow();
        assertThat(close.getType()).isEqualTo(CommandType.CLOSE);

        deviceService.completeCommand(close.getId());
        assertThat(commands.findNextDeliverable(DEVICE_ID, LocalDateTime.now().plusDays(1))).isEmpty();
    }

    @Test
    void 닫히기_전에_반납하면_닫기_예약이_취소된다() {
        Long userId = rentAndOpen();
        DeviceCommand close = commands.findNextDeliverable(DEVICE_ID, LocalDateTime.now().plusSeconds(61)).orElseThrow();

        umbrellaService.returnUmbrella(userId, DEVICE_ID);

        assertThat(close.getStatus()).isEqualTo(CommandStatus.CANCELLED);
        PollResponse next = deviceService.pollLatestCommand(DEVICE_ID);
        assertThat(next.type()).isEqualTo("RETURN");
        deviceService.completeCommand(next.commandId());
        assertThat(commands.findNextDeliverable(DEVICE_ID, LocalDateTime.now().plusDays(1))).isEmpty();
    }

    private Long rentAndOpen() {
        umbrellas.saveAndFlush(new Umbrella(DEVICE_ID, UmbrellaStatus.AVAILABLE));
        User user = users.saveAndFlush(User.builder().email("auto-close@example.com").name("테스트").build());
        umbrellaService.rentUmbrella(user.getId(), DEVICE_ID);
        PollResponse rent = deviceService.pollLatestCommand(DEVICE_ID);
        assertThat(rent.type()).isEqualTo("RENT");
        deviceService.completeCommand(rent.commandId());
        return user.getId();
    }
}
