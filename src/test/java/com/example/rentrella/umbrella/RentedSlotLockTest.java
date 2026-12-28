package com.example.rentrella.umbrella;

import com.example.rentrella.admin.AdminService;
import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.domain.UserRole;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.dto.PollResponse;
import com.example.rentrella.device.service.DeviceService;
import com.example.rentrella.umbrella.dto.SlotStatusResponse;
import com.example.rentrella.umbrella.entity.LockReason;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import com.example.rentrella.umbrella.service.UmbrellaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 대여 중인 칸을 관리자가 바로 잠그고 푸는 흐름. 자동 닫힘은 이 흐름과 무관하므로 끈다. */
@SpringBootTest(properties = "app.device.auto-close-seconds=0")
@Transactional
class RentedSlotLockTest {

    private static final long DEVICE_ID = 81L;

    @Autowired UmbrellaService umbrellaService;
    @Autowired AdminService adminService;
    @Autowired DeviceService deviceService;
    @Autowired UmbrellaRepository umbrellas;
    @Autowired UserRepository users;

    private Long userId;
    private Long adminId;

    @BeforeEach
    void rent() {
        umbrellas.saveAndFlush(new Umbrella(DEVICE_ID, UmbrellaStatus.AVAILABLE));
        userId = users.saveAndFlush(User.builder().email("rented-lock@example.com").name("학생").build()).getId();
        adminId = users.saveAndFlush(User.builder().email("rented-lock-admin@example.com").name("관리자")
                .role(UserRole.ADMIN).build()).getId();
        umbrellaService.rentUmbrella(userId, DEVICE_ID);
        deviceService.completeCommand(deviceService.pollLatestCommand(DEVICE_ID).commandId());
    }

    @Test
    void 대여_중인_칸을_잠그면_대여는_유지되고_반납만_막힌다() {
        SlotStatusResponse locked = umbrellaService.lockSlotByAdmin(adminId, DEVICE_ID, LockReason.MAINTENANCE, "점검");

        assertThat(locked.status()).isEqualTo(UmbrellaStatus.LOCKED);
        assertThat(locked.rentalStatus()).isEqualTo(SlotStatusResponse.RentalStatus.RENTED_BY_OTHER);
        assertThat(slot().rentalStatus()).isEqualTo(SlotStatusResponse.RentalStatus.RENTED_BY_ME);
        assertThat(slot().message()).isEqualTo("점검");
        assertThat(umbrellaService.myRental(userId).hasRental()).isTrue();
        assertThat(umbrellaService.myRental(userId).unavailableReason()).isEqualTo("SLOT_LOCKED");
        assertThatThrownBy(() -> umbrellaService.returnUmbrella(userId, DEVICE_ID))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("반납 처리");
        assertThat(deviceService.pollLatestCommand(DEVICE_ID)).isEqualTo(PollResponse.none());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void 잠금을_풀면_반납_처리되고_같은_학생이_다시_빌릴_수_있다(boolean all) {
        adminService.lockUmbrella(DEVICE_ID, true);
        if (all) adminService.lockAll(false); else adminService.lockUmbrella(DEVICE_ID, false);

        assertThat(umbrellaService.myRental(userId).hasRental()).isFalse();
        assertThat(slot().status()).isEqualTo(UmbrellaStatus.AVAILABLE);
        assertThat(slot().rentalStatus()).isNull();
        umbrellaService.rentUmbrella(userId, DEVICE_ID);
        adminService.lockUmbrella(DEVICE_ID, false);
        assertThat(umbrellaService.myRental(userId).hasRental()).isTrue();
        assertThat(deviceService.pollLatestCommand(DEVICE_ID).type()).isEqualTo("RENT");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void 관리자가_열거나_닫은_칸도_대여한_사용자에게_잠긴_칸으로_알린다(boolean open) {
        if (open) adminService.open(DEVICE_ID); else adminService.close(DEVICE_ID);

        assertThat(umbrellaService.myRental(userId).hasRental()).isTrue();
        assertThat(umbrellaService.myRental(userId).unavailableReason()).isEqualTo("SLOT_LOCKED");

        adminService.release(DEVICE_ID);
        assertThat(umbrellaService.myRental(userId).unavailableReason()).isNull();
    }

    @Test
    void 잠근_칸은_관리_해제를_해도_잠금을_풀_때까지_잠긴_칸으로_알린다() {
        adminService.lockUmbrella(DEVICE_ID, true);
        adminService.close(DEVICE_ID);

        adminService.release(DEVICE_ID);
        assertThat(umbrellaService.myRental(userId).unavailableReason()).isEqualTo("SLOT_LOCKED");

        adminService.lockUmbrella(DEVICE_ID, false);
        assertThat(umbrellaService.myRental(userId).unavailableReason()).isNull();
    }

    @Test
    void 전체_잠금과_해제로_대여를_종료한다() {
        adminService.lockAll(true);
        assertThat(slot().status()).isEqualTo(UmbrellaStatus.LOCKED);
        assertThat(umbrellaService.myRental(userId).hasRental()).isTrue();
        adminService.lockAll(false);
        assertThat(umbrellaService.myRental(userId).hasRental()).isFalse();
        assertThat(slot().status()).isEqualTo(UmbrellaStatus.AVAILABLE);
    }

    private SlotStatusResponse slot() {
        return umbrellaService.slots(userId).stream()
                .filter(slot -> slot.deviceId().equals(DEVICE_ID)).findFirst().orElseThrow();
    }
}
