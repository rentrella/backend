package com.example.rentrella.device;

import com.example.rentrella.admin.AdminService;
import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.domain.UserRole;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.dto.PollResponse;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.device.service.DeviceService;
import com.example.rentrella.umbrella.dto.SlotStatusResponse;
import com.example.rentrella.umbrella.entity.LockReason;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import com.example.rentrella.umbrella.service.UmbrellaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 대여·반납한 칸이 열리기를 기다리는 동안 opening이, 열린 칸이 닫히기를 기다리는 동안 closing과 closesAt이 표시되는지. */
@SpringBootTest(properties = "app.device.auto-close-seconds=60")
@Transactional
class SlotClosingStatusTest {

    private static final long DEVICE_ID = 77L;
    private static final long OTHER_DEVICE_ID = 78L;

    @Autowired UmbrellaService umbrellaService;
    @Autowired AdminService adminService;
    @Autowired DeviceService deviceService;
    @Autowired DeviceCommandRepository commands;
    @Autowired UmbrellaRepository umbrellas;
    @Autowired UserRepository users;

    private Long userId;

    @BeforeEach
    void setUp() {
        umbrellas.saveAndFlush(new Umbrella(DEVICE_ID, UmbrellaStatus.AVAILABLE));
        umbrellas.saveAndFlush(new Umbrella(OTHER_DEVICE_ID, UmbrellaStatus.AVAILABLE));
        userId = users.saveAndFlush(User.builder().email("closing@example.com").name("테스트").build()).getId();
    }

    @Test
    void 대여_명령이_완료되기_전에는_닫히는_중이_아니다() {
        umbrellaService.rentUmbrella(userId, DEVICE_ID);

        assertNotClosing(slot(DEVICE_ID));
        assertThat(umbrellaService.myRental(userId).closing()).isFalse();
        assertThat(umbrellaService.myRental(userId).closesAt()).isNull();
    }

    @Test
    void 대여하면_기기가_열었다고_보고할_때까지_열리는_중이다() {
        umbrellaService.rentUmbrella(userId, DEVICE_ID);
        assertOpening(true);
        assertThat(slot(OTHER_DEVICE_ID).opening()).isFalse();
        assertThatThrownBy(() -> umbrellaService.returnUmbrella(userId, DEVICE_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("우산 칸이 열리는 중입니다. 칸이 닫힌 뒤에 반납할 수 있습니다.");

        completeNext(CommandType.RENT);
        assertOpening(false);
        assertThat(slot(DEVICE_ID).closing()).isTrue();
        assertThatThrownBy(() -> umbrellaService.returnUmbrella(userId, DEVICE_ID))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("우산 칸이 닫힌 뒤에 반납할 수 있습니다.");

        deviceService.completeCommand(pendingClose().getId());
        assertOpening(false);
        assertNotClosing(slot(DEVICE_ID));
    }

    @Test
    void 반납한_칸도_기기가_열었다고_보고할_때까지_열리는_중이다() {
        rentAndClose();
        umbrellaService.returnUmbrella(userId, DEVICE_ID);

        assertThat(slot(DEVICE_ID).opening()).isTrue();
        assertThat(umbrellaService.myRental(userId).opening()).isFalse();

        completeNext(CommandType.RETURN);
        assertThat(slot(DEVICE_ID).opening()).isFalse();
    }

    @Test
    void 기기가_답이_없는_칸은_관리자가_열고_관리를_해제하면_반납할_수_있다() {
        umbrellaService.rentUmbrella(userId, DEVICE_ID);

        adminService.open(DEVICE_ID);
        assertOpening(false);

        adminService.release(DEVICE_ID);
        umbrellaService.returnUmbrella(userId, DEVICE_ID);
        assertThat(umbrellaService.myRental(userId).hasRental()).isFalse();
    }

    @Test
    void 대여_명령이_완료되면_1분_뒤까지_닫히는_중이다() {
        umbrellaService.rentUmbrella(userId, DEVICE_ID);
        LocalDateTime before = LocalDateTime.now();
        completeNext(CommandType.RENT);
        LocalDateTime after = LocalDateTime.now();

        SlotStatusResponse slot = slot(DEVICE_ID);
        assertThat(slot.closing()).isTrue();
        assertThat(slot.closesAt()).isBetween(before.plusSeconds(60), after.plusSeconds(60));
        assertThat(slot.status()).isEqualTo(UmbrellaStatus.RENTED);
        assertNotClosing(slot(OTHER_DEVICE_ID));

        var me = umbrellaService.myRental(userId);
        assertThat(me.closing()).isTrue();
        assertThat(me.closesAt()).isEqualTo(slot.closesAt());
    }

    @Test
    void 닫기_시각이_지나도_완료_보고_전까지는_닫히는_중이다() {
        umbrellaService.rentUmbrella(userId, DEVICE_ID);
        completeNext(CommandType.RENT);
        DeviceCommand close = pendingClose();

        assertThat(commands.findNextDeliverable(DEVICE_ID, close.getAvailableAt().plusSeconds(1))).contains(close);
        assertThat(slot(DEVICE_ID).closing()).isTrue();
    }

    @Test
    void 반납_명령이_완료되면_닫히는_중이다() {
        rentAndClose();
        umbrellaService.returnUmbrella(userId, DEVICE_ID);
        assertNotClosing(slot(DEVICE_ID));

        completeNext(CommandType.RETURN);

        SlotStatusResponse slot = slot(DEVICE_ID);
        assertThat(slot.closing()).isTrue();
        assertThat(slot.closesAt()).isEqualTo(pendingClose().getAvailableAt());
        assertThat(slot.status()).isEqualTo(UmbrellaStatus.AVAILABLE);
        assertThat(umbrellaService.myRental(userId).closing()).isFalse();
    }

    @Test
    void 닫기_명령이_완료되면_닫히는_중이_아니다() {
        rentAndClose();

        assertNotClosing(slot(DEVICE_ID));
        var me = umbrellaService.myRental(userId);
        assertThat(me.closing()).isFalse();
        assertThat(me.closesAt()).isNull();
    }

    @Test
    void 관리자가_열어_닫기_예약이_취소되면_닫히는_중이_아니다() {
        umbrellaService.rentUmbrella(userId, DEVICE_ID);
        completeNext(CommandType.RENT);

        adminService.open(DEVICE_ID);

        assertNotClosing(slot(DEVICE_ID));
    }

    @Test
    void 닫히는_중인_칸을_잠그면_잠금_응답에도_표시된다() {
        rentAndClose();
        umbrellaService.returnUmbrella(userId, DEVICE_ID);
        completeNext(CommandType.RETURN);
        User admin = users.saveAndFlush(User.builder().email("closing-admin@example.com").name("관리자")
                .role(UserRole.ADMIN).build());

        SlotStatusResponse locked = umbrellaService.lockSlotByAdmin(admin.getId(), DEVICE_ID, LockReason.BROKEN, null);

        assertThat(locked.closing()).isTrue();
        assertThat(locked.closesAt()).isEqualTo(pendingClose().getAvailableAt());
    }

    private void rentAndClose() {
        umbrellaService.rentUmbrella(userId, DEVICE_ID);
        completeNext(CommandType.RENT);
        deviceService.completeCommand(pendingClose().getId());
    }

    private DeviceCommand pendingClose() {
        DeviceCommand close = commands.findNextDeliverable(DEVICE_ID, LocalDateTime.now().plusSeconds(61)).orElseThrow();
        assertThat(close.getType()).isEqualTo(CommandType.CLOSE);
        return close;
    }

    private void completeNext(CommandType type) {
        PollResponse command = deviceService.pollLatestCommand(DEVICE_ID);
        assertThat(command.type()).isEqualTo(type.name());
        deviceService.completeCommand(command.commandId());
    }

    private SlotStatusResponse slot(long deviceId) {
        return umbrellaService.slots(userId).stream()
                .filter(slot -> slot.deviceId() == deviceId)
                .findFirst().orElseThrow();
    }

    private void assertOpening(boolean opening) {
        assertThat(slot(DEVICE_ID).opening()).isEqualTo(opening);
        assertThat(umbrellaService.myRental(userId).opening()).isEqualTo(opening);
    }

    private static void assertNotClosing(SlotStatusResponse slot) {
        assertThat(slot.closing()).isFalse();
        assertThat(slot.closesAt()).isNull();
    }
}
