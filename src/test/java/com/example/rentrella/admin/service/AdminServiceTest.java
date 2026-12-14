package com.example.rentrella.admin.service;

import com.example.rentrella.admin.dto.response.AdminActionResponse;
import com.example.rentrella.admin.dto.response.RentalLogResponse;
import com.example.rentrella.admin.exception.AdminException;
import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.domain.UserRole;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.Device;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.device.repository.DeviceRepository;
import com.example.rentrella.umbrella.entity.RentalLog;
import com.example.rentrella.umbrella.entity.RentalStatus;
import com.example.rentrella.umbrella.repository.RentalLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private DeviceRepository deviceRepository;

    @Mock
    private DeviceCommandRepository deviceCommandRepository;

    @Mock
    private RentalLogRepository rentalLogRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AdminService adminService;

    private Device newDevice() {
        Device device = new Device();
        ReflectionTestUtils.setField(device, "deviceId", 1L);
        return device;
    }

    @Test
    void 존재하는_우산_꽂이를_잠근다() {
        Device device = newDevice();
        given(deviceRepository.findById(1L)).willReturn(Optional.of(device));

        AdminActionResponse response = adminService.lockUmbrella(1L, true);

        assertThat(device.isLocked()).isTrue();
        verify(deviceRepository).save(device);
        assertThat(response).isEqualTo(AdminActionResponse.success());
    }

    @Test
    void locked가_false면_우산_꽂이_잠금을_해제한다() {
        Device device = newDevice();
        device.lock();
        given(deviceRepository.findById(1L)).willReturn(Optional.of(device));

        adminService.lockUmbrella(1L, false);

        assertThat(device.isLocked()).isFalse();
        verify(deviceRepository).save(device);
    }

    @Test
    void 대여_중인_우산_꽂이를_잠그면_409_예외를_던진다() {
        Device device = newDevice();
        device.borrow();
        given(deviceRepository.findById(1L)).willReturn(Optional.of(device));

        assertThatThrownBy(() -> adminService.lockUmbrella(1L, true))
                .isInstanceOf(AdminException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);

        assertThat(device.isLocked()).isFalse();
        verify(deviceRepository, never()).save(any());
    }

    @Test
    void 존재하지_않는_우산_꽂이를_잠그면_404_예외를_던진다() {
        given(deviceRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> adminService.lockUmbrella(1L, true))
                .isInstanceOf(AdminException.class)
                .extracting("status").isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void 존재하는_우산_꽂이를_열면_명령을_생성한다() {
        given(deviceRepository.findById(1L)).willReturn(Optional.of(newDevice()));

        AdminActionResponse response = adminService.openUmbrellaSlot(1L);

        ArgumentCaptor<DeviceCommand> commandCaptor = ArgumentCaptor.forClass(DeviceCommand.class);
        verify(deviceCommandRepository).save(commandCaptor.capture());
        assertThat(commandCaptor.getValue().getDeviceId()).isEqualTo(1L);
        assertThat(commandCaptor.getValue().getStatus()).isEqualTo(CommandStatus.PENDING);
        assertThat(response).isEqualTo(AdminActionResponse.of("명령 접수됨"));
    }

    @Test
    void 우산_꽂이를_열때_기존에_대기중이던_명령이_있으면_취소한다() {
        given(deviceRepository.findById(1L)).willReturn(Optional.of(newDevice()));

        DeviceCommand stalePending = new DeviceCommand(1L, CommandStatus.PENDING);
        given(deviceCommandRepository.findAllByDeviceIdAndStatus(1L, CommandStatus.PENDING))
                .willReturn(List.of(stalePending));

        adminService.openUmbrellaSlot(1L);

        assertThat(stalePending.getStatus()).isEqualTo(CommandStatus.CANCELLED);
        verify(deviceCommandRepository).saveAll(List.of(stalePending));
    }

    @Test
    void 존재하지_않는_우산_꽂이를_열면_예외를_던지고_명령을_생성하지_않는다() {
        given(deviceRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> adminService.openUmbrellaSlot(1L))
                .isInstanceOf(IllegalArgumentException.class);

        verify(deviceCommandRepository, never()).save(any());
    }

    @Test
    void 존재하는_유저를_대여_금지_처리한다() {
        User user = User.builder().email("user@test.com").password("x").name("테스트유저").role(UserRole.USER).build();
        given(userRepository.findById(1L)).willReturn(Optional.of(user));

        AdminActionResponse response = adminService.lockUser(1L);

        assertThat(user.getEndBanned()).isEqualTo(LocalDate.now().plusDays(7));
        verify(userRepository).save(user);
        assertThat(response).isEqualTo(AdminActionResponse.of("대여 금지 처리 완료"));
    }

    @Test
    void 존재하지_않는_유저를_대여_금지_처리하면_예외를_던진다() {
        given(userRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> adminService.lockUser(1L))
                .isInstanceOf(IllegalArgumentException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void 대여_반납_로그를_최신순으로_조회한다() {
        RentalLog log = new RentalLog(1L, 5L, RentalStatus.BORROW);
        given(rentalLogRepository.findAllByOrderByLogIdDesc()).willReturn(List.of(log));

        List<RentalLogResponse> responses = adminService.getRentalLogs();

        assertThat(responses).containsExactly(RentalLogResponse.of(log));
    }
}
