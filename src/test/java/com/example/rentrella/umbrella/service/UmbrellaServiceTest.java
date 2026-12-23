package com.example.rentrella.umbrella.service;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.alarm.NotificationService;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.Device;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.device.repository.DeviceRepository;
import com.example.rentrella.umbrella.dto.SlotStatusResponse;
import com.example.rentrella.umbrella.entity.LockReason;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.dto.response.MyUmbrellaStatus;
import com.example.rentrella.umbrella.repository.RentalRepository;
import com.example.rentrella.umbrella.repository.RentalRepository.ActiveSlotRental;
import com.example.rentrella.umbrella.repository.RentalLogRepository;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import java.util.Optional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UmbrellaServiceTest {
    @Mock UmbrellaRepository umbrellas;
    @Mock RentalRepository rentals;
    @Mock UserRepository users;
    @Mock DeviceCommandRepository commands;
    @Mock DeviceRepository devices;
    @Mock RentalLogRepository legacyLogs;
    @Mock NotificationService notifications;
    @InjectMocks UmbrellaService service;

    @Test
    void 슬롯_목록에서_내_대여와_다른_사람의_대여와_연체를_구분한다() {
        given(umbrellas.findAll()).willReturn(List.of(
                new Umbrella(1L, UmbrellaStatus.RENTED),
                new Umbrella(2L, UmbrellaStatus.RENTED),
                new Umbrella(3L, UmbrellaStatus.RENTED)));
        LocalDateTime now = LocalDateTime.now();
        List<ActiveSlotRental> activeRentals = List.of(
                slotRental(1L, 3L, now.minusDays(1)),
                slotRental(2L, 4L, now.minusDays(2)),
                slotRental(3L, null, now.minusDays(8)));
        given(rentals.findActiveSlotRentals()).willReturn(activeRentals);

        var slots = service.slots(3L);
        assertThat(slots).extracting(SlotStatusResponse::message).containsExactly(
                "내가 대여 중입니다.", "다른 사용자가 대여 중입니다.", "반납 기한이 지났습니다.");
        assertThat(slots).containsExactly(
                new SlotStatusResponse(1L, UmbrellaStatus.RENTED, null, null,
                        SlotStatusResponse.RentalStatus.RENTED_BY_ME, "내가 대여 중입니다.", false, null, false),
                new SlotStatusResponse(2L, UmbrellaStatus.RENTED, null, null,
                        SlotStatusResponse.RentalStatus.RENTED_BY_OTHER, "다른 사용자가 대여 중입니다.", false, null, false),
                new SlotStatusResponse(3L, UmbrellaStatus.RENTED, null, null,
                        SlotStatusResponse.RentalStatus.OVERDUE, "반납 기한이 지났습니다.", false, null, false));
    }

    private ActiveSlotRental slotRental(Long deviceId, Long userId, LocalDateTime rentedAt) {
        ActiveSlotRental rental = mock(ActiveSlotRental.class);
        given(rental.getDeviceId()).willReturn(deviceId);
        if (userId != null) given(rental.getUserId()).willReturn(userId);
        given(rental.getRentedAt()).willReturn(rentedAt);
        return rental;
    }

    private User user() {
        return User.builder().email("s123@gsm.hs.kr").name("학생").build();
    }

    @Test
    void 내_대여_조회는_대여와_연체를_구분한다() {
        User user = user();
        given(users.findById(3L)).willReturn(Optional.of(user));
        given(umbrellas.count()).willReturn(10L);
        given(umbrellas.countByStatusAndManagedFalse(UmbrellaStatus.AVAILABLE)).willReturn(4L);
        Rental rental = new Rental(user, new Umbrella(1L, UmbrellaStatus.RENTED), LocalDateTime.now().minusDays(2));
        given(rentals.findByUserIdAndReturnedAtIsNull(3L)).willReturn(Optional.of(rental));

        var renting = service.myRental(3L);
        assertThat(renting.status()).isEqualTo(MyUmbrellaStatus.RENTING);
        assertThat(renting.hasRental()).isTrue();
        assertThat(renting.deviceId()).isEqualTo(1L);
        assertThat(renting.dueAt()).isEqualTo(renting.rentedAt().plusWeeks(1));
        assertThat(renting.totalCount()).isEqualTo(10);
        assertThat(renting.availableCount()).isEqualTo(4);

        given(rentals.findByUserIdAndReturnedAtIsNull(3L)).willReturn(Optional.of(
                new Rental(user, new Umbrella(1L, UmbrellaStatus.RENTED), LocalDateTime.now().minusDays(8))));
        assertThat(service.myRental(3L).status()).isEqualTo(MyUmbrellaStatus.OVERDUE);
    }

    @Test
    void 대여가_없으면_가용_우산과_사용자_잠금에_따라_상태를_반환한다() {
        User user = user();
        given(users.findById(3L)).willReturn(Optional.of(user));
        given(umbrellas.countByStatusAndManagedFalse(UmbrellaStatus.AVAILABLE)).willReturn(2L, 0L, 2L);

        var available = service.myRental(3L);
        assertThat(available.status()).isEqualTo(MyUmbrellaStatus.AVAILABLE);
        assertThat(available.unavailableReason()).isNull();
        assertThat(available.rentedAt()).isNull();

        var empty = service.myRental(3L);
        assertThat(empty.status()).isEqualTo(MyUmbrellaStatus.UNAVAILABLE);
        assertThat(empty.unavailableReason()).isEqualTo("NO_AVAILABLE_UMBRELLA");

        user.changeEndBanned(LocalDate.now().plusDays(2));
        var locked = service.myRental(3L);
        assertThat(locked.status()).isEqualTo(MyUmbrellaStatus.UNAVAILABLE);
        assertThat(locked.locked()).isTrue();
        assertThat(locked.lockAvailableAt()).isEqualTo(user.getEndBanned().plusDays(1).atStartOfDay());
        assertThat(locked.unavailableReason()).isEqualTo("USER_LOCKED");
    }

    @Test
    void 대여하면_사용자와_칸과_기록이_갱신된다() {
        User user = user();
        Umbrella umbrella = new Umbrella(1L, UmbrellaStatus.AVAILABLE);
        Device device = new Device();
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));
        given(rentals.findByUserIdAndReturnedAtIsNull(3L)).willReturn(Optional.empty());
        given(umbrellas.findByDeviceIdForUpdate(1L)).willReturn(Optional.of(umbrella));
        given(devices.findById(1L)).willReturn(Optional.of(device));

        service.rentUmbrella(3L, 1L);

        assertThat(user.isHasBorrowedUmbrella()).isTrue();
        assertThat(umbrella.getStatus()).isEqualTo(UmbrellaStatus.RENTED);
        assertThat(device.isBorrowed()).isTrue();
        verify(rentals).save(any(Rental.class));
        verify(legacyLogs).save(any(com.example.rentrella.umbrella.entity.RentalLog.class));
        ArgumentCaptor<DeviceCommand> command = ArgumentCaptor.forClass(DeviceCommand.class);
        verify(commands).save(command.capture());
        assertThat(command.getValue().getType()).isEqualTo(CommandType.RENT);
    }

    @Test
    void 이미_대여중인_사용자는_추가_대여할_수_없다() {
        User user = user();
        user.borrowUmbrella();
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));
        assertThatThrownBy(() -> service.rentUmbrella(3L, 1L)).isInstanceOf(IllegalStateException.class);
        verify(commands, never()).save(any());
    }

    @Test
    void 대여_플래그가_없어도_반납_안_된_대여가_있으면_추가_대여할_수_없다() {
        User user = user();
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));
        given(rentals.findByUserIdAndReturnedAtIsNull(any())).willReturn(Optional.of(
                new Rental(user, new Umbrella(2L, UmbrellaStatus.RENTED))));

        assertThatThrownBy(() -> service.rentUmbrella(3L, 1L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("이미 대여 중입니다.");
        verify(commands, never()).save(any());
        verify(rentals, never()).save(any());
    }

    @Test
    void 대여로_열린_칸이_닫히기_전에는_반납을_거절한다() {
        User user = user();
        user.borrowUmbrella();
        Umbrella umbrella = new Umbrella(1L, UmbrellaStatus.RENTED);
        Rental rental = new Rental(user, umbrella);
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));
        given(rentals.findByUserIdAndReturnedAtIsNull(3L)).willReturn(Optional.of(rental));
        given(umbrellas.findByDeviceIdForUpdate(1L)).willReturn(Optional.of(umbrella));
        given(commands.existsByDeviceIdAndStatusAndTypeIn(1L, CommandStatus.PENDING,
                java.util.List.of("RENT", "CLOSE"))).willReturn(true);

        assertThatThrownBy(() -> service.returnUmbrella(3L, 1L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("우산 칸이 닫힌 뒤에 반납할 수 있습니다.");
        assertThat(rental.getReturnedAt()).isNull();
        assertThat(umbrella.getStatus()).isEqualTo(UmbrellaStatus.RENTED);
        verify(commands, never()).save(any());
    }

    @Test
    void 전체_잠금_중_반납되면_ALL_LOCKED_사유로_잠긴다() {
        User user = user();
        user.borrowUmbrella();
        Umbrella umbrella = new Umbrella(1L, UmbrellaStatus.RENTED);
        umbrella.reserveLock(LockReason.ALL_LOCKED);
        Device device = new Device();
        device.borrow();
        device.setLocked(true);
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));
        given(rentals.findByUserIdAndReturnedAtIsNull(3L)).willReturn(Optional.of(new Rental(user, umbrella)));
        given(umbrellas.findByDeviceIdForUpdate(1L)).willReturn(Optional.of(umbrella));
        given(devices.findById(1L)).willReturn(Optional.of(device));

        service.returnUmbrella(3L, 1L);

        assertThat(umbrella.getStatus()).isEqualTo(UmbrellaStatus.LOCKED);
        assertThat(umbrella.getLockReason()).isEqualTo(LockReason.ALL_LOCKED);
    }

    @Test
    void 대여_중인_칸의_예약된_잠금_사유는_칸_상태에_노출하지_않는다() {
        Umbrella rented = new Umbrella(1L, UmbrellaStatus.RENTED);
        rented.reserveLock(LockReason.ALL_LOCKED);
        given(umbrellas.findAll()).willReturn(java.util.List.of(rented));

        assertThat(service.slots(3L)).containsExactly(
                new SlotStatusResponse(1L, UmbrellaStatus.RENTED, null, null,
                        SlotStatusResponse.RentalStatus.RENTED, "대여 중입니다.", false, null, false));
    }

    @Test
    void 반납하면_기록을_닫고_칸을_비운다() {
        User user = user();
        user.borrowUmbrella();
        Umbrella umbrella = new Umbrella(1L, UmbrellaStatus.RENTED);
        Device device = new Device();
        device.borrow();
        Rental rental = new Rental(user, umbrella);
        org.springframework.test.util.ReflectionTestUtils.setField(rental, "id", 5L);
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));
        given(rentals.findByUserIdAndReturnedAtIsNull(3L)).willReturn(Optional.of(rental));
        given(umbrellas.findByDeviceIdForUpdate(1L)).willReturn(Optional.of(umbrella));
        given(devices.findById(1L)).willReturn(Optional.of(device));

        service.returnUmbrella(3L, 1L);

        assertThat(rental.getReturnedAt()).isNotNull();
        assertThat(user.isHasBorrowedUmbrella()).isFalse();
        assertThat(umbrella.getStatus()).isEqualTo(UmbrellaStatus.AVAILABLE);
        assertThat(device.isBorrowed()).isFalse();
        verify(legacyLogs).save(any(com.example.rentrella.umbrella.entity.RentalLog.class));
        ArgumentCaptor<DeviceCommand> command = ArgumentCaptor.forClass(DeviceCommand.class);
        verify(commands).save(command.capture());
        assertThat(command.getValue().getType()).isEqualTo(CommandType.RETURN);
        verify(notifications).create(user, rental, "RETURNED", "우산 반납이 처리되었습니다.", "returned:5");
    }

    @Test
    void 새_대여_명령_전에_기존_대기_명령을_취소한다() {
        User user = user();
        Umbrella umbrella = new Umbrella(1L, UmbrellaStatus.AVAILABLE);
        DeviceCommand old = new DeviceCommand(1L, CommandStatus.PENDING);
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));
        given(rentals.findByUserIdAndReturnedAtIsNull(3L)).willReturn(Optional.empty());
        given(umbrellas.findByDeviceIdForUpdate(1L)).willReturn(Optional.of(umbrella));
        given(commands.findAllByDeviceIdAndStatus(1L, CommandStatus.PENDING)).willReturn(java.util.List.of(old));

        service.rentUmbrella(3L, 1L);

        assertThat(old.getStatus()).isEqualTo(CommandStatus.CANCELLED);
        verify(commands).saveAll(java.util.List.of(old));
    }

    private User admin() {
        User admin = User.builder().email("admin@gsm.hs.kr").name("관리자")
                .role(com.example.rentrella.auth.domain.UserRole.ADMIN).build();
        org.springframework.test.util.ReflectionTestUtils.setField(admin, "id", 99L);
        return admin;
    }

    @Test
    void 관리자가_칸을_잠그면_사유가_저장되고_관리자에게_알린다() {
        Umbrella umbrella = new Umbrella(2L, UmbrellaStatus.AVAILABLE);
        Device device = new Device();
        User admin = admin();
        given(users.findById(99L)).willReturn(Optional.of(admin));
        given(umbrellas.findByDeviceIdForUpdate(2L)).willReturn(Optional.of(umbrella));
        given(devices.findById(2L)).willReturn(Optional.of(device));
        given(users.findAllByRole(com.example.rentrella.auth.domain.UserRole.ADMIN)).willReturn(java.util.List.of(admin));

        var result = service.lockSlotByAdmin(99L, 2L, LockReason.BROKEN, "모터 고장");

        assertThat(result).isEqualTo(new SlotStatusResponse(2L, UmbrellaStatus.LOCKED, LockReason.BROKEN, "모터 고장", null, null, false, null, false));
        assertThat(device.isLocked()).isTrue();
        verify(notifications).create(org.mockito.ArgumentMatchers.eq(admin), org.mockito.ArgumentMatchers.eq("SLOT_LOCKED"),
                org.mockito.ArgumentMatchers.contains("2번 칸"), any());
    }

    @Test
    void 관리자도_대여_중이거나_이미_잠긴_칸을_잠글_수_없다() {
        given(users.findById(99L)).willReturn(Optional.of(admin()));
        given(umbrellas.findByDeviceIdForUpdate(2L)).willReturn(Optional.of(new Umbrella(2L, UmbrellaStatus.RENTED)));
        assertThatThrownBy(() -> service.lockSlotByAdmin(99L, 2L, LockReason.BROKEN, null))
                .isInstanceOf(IllegalStateException.class);

        given(umbrellas.findByDeviceIdForUpdate(2L)).willReturn(Optional.of(new Umbrella(2L, UmbrellaStatus.LOCKED)));
        assertThatThrownBy(() -> service.lockSlotByAdmin(99L, 2L, LockReason.BROKEN, null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 개별_칸을_잠글_때_전체잠금_사유를_쓸_수_없다() {
        given(users.findById(99L)).willReturn(Optional.of(admin()));
        assertThatThrownBy(() -> service.lockSlotByAdmin(99L, 2L, LockReason.ALL_LOCKED, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 칸별_상태에_잠금_사유를_포함한다() {
        Umbrella locked = new Umbrella(2L, UmbrellaStatus.AVAILABLE);
        locked.lock(LockReason.NO_UMBRELLA, "우산 없음");
        given(umbrellas.findAll()).willReturn(java.util.List.of(locked, new Umbrella(1L, UmbrellaStatus.AVAILABLE)));

        assertThat(service.slots(3L)).containsExactly(
                new SlotStatusResponse(1L, UmbrellaStatus.AVAILABLE, null, null, null, null, false, null, false),
                new SlotStatusResponse(2L, UmbrellaStatus.LOCKED, LockReason.NO_UMBRELLA, "우산 없음", null, null, false, null, false));
    }

    @Test
    void 대여_중이면_내_대여_조회에_rentalId를_준다() {
        User user = user();
        given(users.findById(3L)).willReturn(Optional.of(user));
        Rental rental = new Rental(user, new Umbrella(1L, UmbrellaStatus.RENTED), LocalDateTime.now());
        org.springframework.test.util.ReflectionTestUtils.setField(rental, "id", 10L);
        given(rentals.findByUserIdAndReturnedAtIsNull(3L)).willReturn(Optional.of(rental));

        assertThat(service.myRental(3L).rentalId()).isEqualTo(10L);
    }
}
