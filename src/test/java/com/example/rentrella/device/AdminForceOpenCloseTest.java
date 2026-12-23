package com.example.rentrella.device;

import com.example.rentrella.admin.AdminService;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class AdminForceOpenCloseTest {

    private static final long DEVICE_ID = 79L;

    @Autowired UmbrellaService umbrellaService;
    @Autowired AdminService adminService;
    @Autowired DeviceService deviceService;
    @Autowired DeviceCommandRepository commands;
    @Autowired UmbrellaRepository umbrellas;
    @Autowired UserRepository users;

    @ParameterizedTest
    @EnumSource(UmbrellaStatus.class)
    void 칸_상태와_관계없이_열기는_열기만_닫기는_닫기만_한다(UmbrellaStatus status) {
        umbrellas.saveAndFlush(new Umbrella(DEVICE_ID, status));

        adminService.open(DEVICE_ID);
        completeNext("OPEN");
        assertNoPendingCommands();

        adminService.close(DEVICE_ID);
        completeNext("CLOSE");
        assertNoPendingCommands();

        assertThat(slotStatus()).isEqualTo(status);
    }

    @Test
    void 대여_중인_칸을_관리자가_열면_자동으로_닫히지_않는다() {
        rentAndOpen();
        DeviceCommand scheduled = commands.findNextDeliverable(DEVICE_ID, LocalDateTime.now().plusSeconds(61)).orElseThrow();
        assertThat(scheduled.getType()).isEqualTo(CommandType.CLOSE);

        adminService.open(DEVICE_ID);

        assertThat(scheduled.getStatus()).isEqualTo(CommandStatus.CANCELLED);
        completeNext("OPEN");
        assertNoPendingCommands();
    }

    @Test
    void 대여_중인_칸을_관리자가_바로_닫아도_대여는_유지된다() {
        Long userId = rentAndOpen();
        assertThat(deviceService.pollLatestCommand(DEVICE_ID)).isEqualTo(PollResponse.none());

        adminService.close(DEVICE_ID);

        assertThatThrownBy(() -> umbrellaService.returnUmbrella(userId, DEVICE_ID))
                .isInstanceOf(IllegalStateException.class);
        completeNext("CLOSE");
        assertNoPendingCommands();
        assertThat(slotStatus()).isEqualTo(UmbrellaStatus.RENTED);

        umbrellaService.returnUmbrella(userId, DEVICE_ID);
        assertThat(deviceService.pollLatestCommand(DEVICE_ID).type()).isEqualTo("RETURN");
    }

    @Test
    void 열기_직후_닫으면_닫기_명령만_전달된다() {
        umbrellas.saveAndFlush(new Umbrella(DEVICE_ID, UmbrellaStatus.AVAILABLE));

        adminService.open(DEVICE_ID);
        adminService.close(DEVICE_ID);

        completeNext("CLOSE");
        assertNoPendingCommands();
    }

    @Test
    void 없는_칸은_닫을_수_없다() {
        assertThatThrownBy(() -> adminService.close(DEVICE_ID))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void completeNext(String type) {
        PollResponse next = deviceService.pollLatestCommand(DEVICE_ID);
        assertThat(next.type()).isEqualTo(type);
        deviceService.completeCommand(next.commandId());
    }

    private void assertNoPendingCommands() {
        assertThat(commands.findAllByDeviceIdAndStatus(DEVICE_ID, CommandStatus.PENDING)).isEmpty();
    }

    private UmbrellaStatus slotStatus() {
        return umbrellas.findByDeviceId(DEVICE_ID).orElseThrow().getStatus();
    }

    private Long rentAndOpen() {
        umbrellas.saveAndFlush(new Umbrella(DEVICE_ID, UmbrellaStatus.AVAILABLE));
        User user = users.saveAndFlush(User.builder().email("force-close@example.com").name("테스트").build());
        umbrellaService.rentUmbrella(user.getId(), DEVICE_ID);
        completeNext("RENT");
        return user.getId();
    }
}
