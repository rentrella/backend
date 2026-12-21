package com.example.rentrella.device;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.dto.PollResponse;
import com.example.rentrella.device.service.DeviceService;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import com.example.rentrella.umbrella.service.UmbrellaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 서버는 여는 명령만 보내고, 기기가 스스로 닫은 뒤 완료를 보고하는 흐름. */
@SpringBootTest
@Transactional
class RentReturnCommandFlowTest {

    private static final long DEVICE_ID = 77L;

    @Autowired UmbrellaService umbrellaService;
    @Autowired DeviceService deviceService;
    @Autowired UmbrellaRepository umbrellas;
    @Autowired UserRepository users;

    @Test
    void 대여_명령이_완료되기_전에는_반납할_수_없다() {
        Long userId = rent();

        assertThatThrownBy(() -> umbrellaService.returnUmbrella(userId, DEVICE_ID))
                .isInstanceOf(IllegalStateException.class);
        assertThat(umbrellas.findByDeviceId(DEVICE_ID).orElseThrow().getStatus()).isEqualTo(UmbrellaStatus.RENTED);
    }

    @Test
    void 대여_명령이_완료되면_닫기_명령_없이_바로_반납할_수_있다() {
        Long userId = rent();
        completeNext("RENT");

        assertThat(deviceService.pollLatestCommand(DEVICE_ID)).isEqualTo(PollResponse.none());

        umbrellaService.returnUmbrella(userId, DEVICE_ID);
        completeNext("RETURN");

        assertThat(deviceService.pollLatestCommand(DEVICE_ID)).isEqualTo(PollResponse.none());
        assertThat(umbrellas.findByDeviceId(DEVICE_ID).orElseThrow().getStatus()).isEqualTo(UmbrellaStatus.AVAILABLE);
    }

    private void completeNext(String type) {
        PollResponse command = deviceService.pollLatestCommand(DEVICE_ID);
        assertThat(command.type()).isEqualTo(type);
        deviceService.completeCommand(command.commandId());
    }

    private Long rent() {
        umbrellas.saveAndFlush(new Umbrella(DEVICE_ID, UmbrellaStatus.AVAILABLE));
        User user = users.saveAndFlush(User.builder().email("command-flow@example.com").name("테스트").build());
        umbrellaService.rentUmbrella(user.getId(), DEVICE_ID);
        return user.getId();
    }
}
