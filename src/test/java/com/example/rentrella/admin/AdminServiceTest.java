package com.example.rentrella.admin;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.alarm.NotificationService;
import com.example.rentrella.device.entity.Device;
import com.example.rentrella.umbrella.repository.RentalLogRepository;
import com.example.rentrella.umbrella.entity.RentalStatus;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.umbrella.entity.LockReason;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.repository.RentalRepository;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    @Mock UserRepository users;
    @Mock UmbrellaRepository umbrellas;
    @Mock DeviceCommandRepository commands;
    @Mock RentalRepository rentals;
    @Mock RentalLogRepository legacyLogs;
    @Mock NotificationService notifications;
    @InjectMocks AdminService service;

    @Test
    void 전체_학생_명단은_가입_여부와_학생_식별자를_반환한다() {
        User registered = User.builder().name("가입 학생").studentNumber("1101").password("encoded").build();
        User unregistered = User.builder().name("미가입 학생").studentNumber("1102").build();
        org.springframework.test.util.ReflectionTestUtils.setField(registered, "id", 1L);
        org.springframework.test.util.ReflectionTestUtils.setField(unregistered, "id", 2L);
        given(users.findAll(Sort.by("studentNumber", "name", "id"))).willReturn(List.of(registered, unregistered));

        var result = service.students();

        assertThat(result).hasSize(2);
        assertThat(result.getFirst().userId()).isEqualTo(1L);
        assertThat(result.getFirst().registered()).isTrue();
        assertThat(result.getLast().registered()).isFalse();
    }

    @Test
    void 전체_메시지는_모든_학생의_알림을_생성한다() {
        User first = User.builder().name("학생1").build();
        User second = User.builder().name("학생2").build();
        org.springframework.test.util.ReflectionTestUtils.setField(first, "id", 1L);
        org.springframework.test.util.ReflectionTestUtils.setField(second, "id", 2L);
        given(users.findAll()).willReturn(List.of(first, second));

        assertThat(service.broadcastMessage("공지")).isEqualTo(2);

        verify(notifications).create(eq(first), eq("ADMIN_MESSAGE"), eq("공지"), startsWith("broadcast:"));
        verify(notifications).create(eq(second), eq("ADMIN_MESSAGE"), eq("공지"), startsWith("broadcast:"));
    }

    @Test
    void 종료일을_지정하지_않으면_7일_대여금지한다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));

        service.lockUser(3L, null);

        assertThat(user.getEndBanned()).isEqualTo(LocalDate.now().plusDays(7));
    }

    @Test
    void 관리자_개방은_기존_명령을_취소하고_OPEN_명령을_보낸다() {
        given(umbrellas.findByDeviceIdForUpdate(1L)).willReturn(Optional.of(new Umbrella(1L, UmbrellaStatus.AVAILABLE)));
        DeviceCommand old = new DeviceCommand(1L, CommandStatus.PENDING);
        given(commands.findAllByDeviceIdAndStatus(1L, CommandStatus.PENDING)).willReturn(List.of(old));

        service.open(1L);

        assertThat(old.getStatus()).isEqualTo(CommandStatus.CANCELLED);
        verify(commands).saveAll(List.of(old));
        org.mockito.ArgumentCaptor<DeviceCommand> captor = org.mockito.ArgumentCaptor.forClass(DeviceCommand.class);
        verify(commands).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(CommandType.OPEN);
    }

    @Test
    void 연체_목록은_진행중인_7일_초과_대여만_반환한다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        org.springframework.test.util.ReflectionTestUtils.setField(user, "id", 3L);
        Rental rental = new Rental(user, new Umbrella(1L, UmbrellaStatus.RENTED), LocalDateTime.now().minusDays(8));
        org.springframework.test.util.ReflectionTestUtils.setField(rental, "id", 5L);
        given(rentals.findByReturnedAtIsNullAndRentedAtBefore(org.mockito.ArgumentMatchers.any()))
                .willReturn(List.of(rental));

        var result = service.overdueRentals();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().rentalId()).isEqualTo(5L);
        assertThat(result.getFirst().overdueMinutes()).isGreaterThan(0);
    }

    @Test
    void 연체가_아닌_대여에는_재알림을_보내지_않는다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        Rental rental = new Rental(user, new Umbrella(1L, UmbrellaStatus.RENTED));
        given(rentals.findByIdForUpdate(5L)).willReturn(Optional.of(rental));

        assertThatThrownBy(() -> service.remindOverdue(5L)).isInstanceOf(IllegalStateException.class);
        org.mockito.Mockito.verifyNoInteractions(notifications);
    }

    @Test
    void 관리자는_연체_대여의_확인_메모를_남길_수_있다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        org.springframework.test.util.ReflectionTestUtils.setField(user, "id", 3L);
        Rental rental = new Rental(user, new Umbrella(1L, UmbrellaStatus.RENTED), LocalDateTime.now().minusDays(8));
        org.springframework.test.util.ReflectionTestUtils.setField(rental, "id", 5L);
        given(rentals.findByIdForUpdate(5L)).willReturn(Optional.of(rental));

        var result = service.reviewOverdue(5L, "연락 완료");

        assertThat(result.reviewNote()).isEqualTo("연락 완료");
        assertThat(result.reviewedAt()).isNotNull();
        assertThat(rental.getReturnedAt()).isNull();
    }

    @Mock com.example.rentrella.device.repository.DeviceRepository devices;

    @Test
    void 관리자_잠금은_사유를_저장하고_해제하면_비운다() {
        Umbrella umbrella = new Umbrella(2L, UmbrellaStatus.AVAILABLE);
        given(umbrellas.findByDeviceIdForUpdate(2L)).willReturn(Optional.of(umbrella));

        service.lockUmbrella(2L, true, LockReason.MAINTENANCE, "점검");
        assertThat(umbrella.getStatus()).isEqualTo(UmbrellaStatus.LOCKED);
        assertThat(umbrella.getLockReason()).isEqualTo(LockReason.MAINTENANCE);
        assertThat(umbrella.getLockNote()).isEqualTo("점검");

        service.lockUmbrella(2L, false, null, null);
        assertThat(umbrella.getStatus()).isEqualTo(UmbrellaStatus.AVAILABLE);
        assertThat(umbrella.getLockReason()).isNull();
        assertThat(umbrella.getLockNote()).isNull();
    }

    @Test
    void 관리자_잠금에서_사유를_생략하면_ETC로_저장한다() {
        Umbrella umbrella = new Umbrella(2L, UmbrellaStatus.AVAILABLE);
        given(umbrellas.findByDeviceIdForUpdate(2L)).willReturn(Optional.of(umbrella));

        service.lockUmbrella(2L, true);

        assertThat(umbrella.getLockReason()).isEqualTo(LockReason.ETC);
    }

    @Test
    void 전체_잠금은_ALL_LOCKED_사유로_저장한다() {
        Umbrella available = new Umbrella(1L, UmbrellaStatus.AVAILABLE);
        Umbrella rented = new Umbrella(2L, UmbrellaStatus.RENTED);
        given(umbrellas.findAllForUpdate()).willReturn(List.of(available, rented));

        service.lockAll(true);

        assertThat(available.getLockReason()).isEqualTo(LockReason.ALL_LOCKED);
        assertThat(rented.getStatus()).isEqualTo(UmbrellaStatus.LOCKED);
        assertThat(rented.getLockReason()).isEqualTo(LockReason.ALL_LOCKED);
    }

    @Test
    void 전체_해제는_기존_잠금_예약도_해제한다() {
        Umbrella rented = new Umbrella(2L, UmbrellaStatus.RENTED);
        rented.reserveLock(LockReason.ALL_LOCKED);
        given(umbrellas.findAllForUpdate()).willReturn(List.of(rented));

        service.lockAll(false);

        assertThat(rented.getStatus()).isEqualTo(UmbrellaStatus.AVAILABLE);
        assertThat(rented.getLockReason()).isNull();
    }

    @Test
    void 대여_중인_칸을_잠갔다가_해제하면_대여를_한번만_종료하고_다시_빌릴_수_있다() {
        User user = User.builder().name("학생").build();
        org.springframework.test.util.ReflectionTestUtils.setField(user, "id", 7L);
        user.borrowUmbrella();
        Umbrella slot = new Umbrella(2L, UmbrellaStatus.RENTED);
        Rental rental = new Rental(user, slot);
        Device device = new Device();
        device.borrow();
        DeviceCommand rent = new DeviceCommand(2L, CommandType.RENT, CommandStatus.PENDING);
        DeviceCommand close = DeviceCommand.closeAt(2L, LocalDateTime.now());
        given(umbrellas.findByDeviceIdForUpdate(2L)).willReturn(Optional.of(slot));
        given(devices.findById(2L)).willReturn(Optional.of(device));
        given(rentals.findByUmbrellaAndReturnedAtIsNull(slot)).willReturn(Optional.of(rental));
        given(commands.findAllByDeviceIdAndStatus(2L, CommandStatus.PENDING)).willReturn(List.of(rent, close));

        service.lockUmbrella(2L, true);
        assertThat(slot.getStatus()).isEqualTo(UmbrellaStatus.LOCKED);
        assertThat(rental.getReturnedAt()).isNull();
        assertThat(user.isHasBorrowedUmbrella()).isTrue();

        service.lockUmbrella(2L, false);
        service.lockUmbrella(2L, false);
        assertThat(rental.getReturnedAt()).isNotNull();
        assertThat(user.isHasBorrowedUmbrella()).isFalse();
        assertThat(device.isAvailable()).isTrue();
        assertThat(slot.getStatus()).isEqualTo(UmbrellaStatus.AVAILABLE);
        assertThat(rent.getStatus()).isEqualTo(CommandStatus.CANCELLED);
        assertThat(close.getStatus()).isEqualTo(CommandStatus.PENDING);
        verify(legacyLogs).save(org.mockito.ArgumentMatchers.argThat(log ->
                log.getStatus() == RentalStatus.RETURN && log.getUserId().equals(7L) && log.getDeviceId().equals(2L)));
    }

    @Test
    void 전체_해제는_잠긴_칸의_대여만_종료한다() {
        Umbrella rented = new Umbrella(2L, UmbrellaStatus.RENTED);
        Umbrella other = new Umbrella(3L, UmbrellaStatus.RENTED);
        Rental rental = new Rental(User.builder().name("학생").build(), rented);
        given(umbrellas.findAllForUpdate()).willReturn(List.of(rented));
        given(rentals.findByUmbrellaAndReturnedAtIsNull(rented)).willReturn(Optional.of(rental));

        service.lockAll(true);
        assertThat(rented.getStatus()).isEqualTo(UmbrellaStatus.LOCKED);
        assertThat(rented.getLockReason()).isEqualTo(LockReason.ALL_LOCKED);
        given(umbrellas.findAllForUpdate()).willReturn(List.of(rented, other));
        service.lockAll(false);

        assertThat(rental.getReturnedAt()).isNotNull();
        assertThat(rented.getStatus()).isEqualTo(UmbrellaStatus.AVAILABLE);
        assertThat(other.getStatus()).isEqualTo(UmbrellaStatus.RENTED);
    }
}
