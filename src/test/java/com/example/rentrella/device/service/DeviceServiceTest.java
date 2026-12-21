package com.example.rentrella.device.service;

import com.example.rentrella.device.dto.CompleteCommandResponse;
import com.example.rentrella.device.dto.PollResponse;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DeviceServiceTest {

    @Mock
    private DeviceCommandRepository deviceCommandRepository;

    private DeviceService deviceService;

    @BeforeEach
    void setUp() {
        deviceService = new DeviceService(deviceCommandRepository, 60);
    }

    @Test
    void 대기중인_명령이_있으면_hasCommand_true와_명령ID를_반환한다() {
        DeviceCommand command = new DeviceCommand(1L, CommandStatus.PENDING);
        ReflectionTestUtils.setField(command, "id", 102L);
        given(deviceCommandRepository.findNextDeliverable(eq(1L), any()))
                .willReturn(Optional.of(command));

        PollResponse response = deviceService.pollLatestCommand(1L);

        assertThat(response).isEqualTo(new PollResponse(true, 102L, "RENT"));
    }

    @Test
    void 대기중인_명령이_없으면_hasCommand_false를_반환한다() {
        given(deviceCommandRepository.findNextDeliverable(eq(1L), any()))
                .willReturn(Optional.empty());

        PollResponse response = deviceService.pollLatestCommand(1L);

        assertThat(response).isEqualTo(PollResponse.none());
    }

    @Test
    void 대기중인_명령을_완료처리하면_상태가_DONE으로_바뀐다() {
        DeviceCommand command = new DeviceCommand(1L, CommandStatus.PENDING);
        given(deviceCommandRepository.findById(102L)).willReturn(Optional.of(command));

        CompleteCommandResponse response = deviceService.completeCommand(102L);

        assertThat(command.getStatus()).isEqualTo(CommandStatus.DONE);
        assertThat(response).isEqualTo(CompleteCommandResponse.success());
        verify(deviceCommandRepository).save(command);
    }

    @ParameterizedTest
    @EnumSource(value = CommandType.class, names = {"RENT", "RETURN"})
    void 대여나_반납_명령이_완료되면_1분_뒤_닫기_명령을_예약한다(CommandType type) {
        DeviceCommand command = new DeviceCommand(1L, type, CommandStatus.PENDING);
        given(deviceCommandRepository.findById(102L)).willReturn(Optional.of(command));
        LocalDateTime before = LocalDateTime.now();

        deviceService.completeCommand(102L);

        ArgumentCaptor<DeviceCommand> saved = ArgumentCaptor.forClass(DeviceCommand.class);
        verify(deviceCommandRepository, times(2)).save(saved.capture());
        DeviceCommand close = saved.getAllValues().get(1);
        assertThat(close.getDeviceId()).isEqualTo(1L);
        assertThat(close.getType()).isEqualTo(CommandType.CLOSE);
        assertThat(close.getStatus()).isEqualTo(CommandStatus.PENDING);
        assertThat(close.getAvailableAt())
                .isBetween(before.plusSeconds(60), LocalDateTime.now().plusSeconds(60));
    }

    @ParameterizedTest
    @EnumSource(value = CommandType.class, names = {"RENT", "RETURN"}, mode = EnumSource.Mode.EXCLUDE)
    void 대여나_반납이_아닌_명령은_닫기를_예약하지_않는다(CommandType type) {
        DeviceCommand command = new DeviceCommand(1L, type, CommandStatus.PENDING);
        given(deviceCommandRepository.findById(102L)).willReturn(Optional.of(command));

        deviceService.completeCommand(102L);

        verify(deviceCommandRepository, times(1)).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = CommandType.class, names = {"RENT", "RETURN"})
    void 자동_닫힘을_끄면_닫기를_예약하지_않는다(CommandType type) {
        DeviceCommand command = new DeviceCommand(1L, type, CommandStatus.PENDING);
        given(deviceCommandRepository.findById(102L)).willReturn(Optional.of(command));

        new DeviceService(deviceCommandRepository, 0).completeCommand(102L);

        verify(deviceCommandRepository, times(1)).save(any());
    }

    @Test
    void 존재하지_않는_명령이면_예외를_던진다() {
        given(deviceCommandRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> deviceService.completeCommand(999L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 이미_완료된_명령이면_예외를_던지고_저장하지_않는다() {
        DeviceCommand command = new DeviceCommand(1L, CommandStatus.DONE);
        given(deviceCommandRepository.findById(102L)).willReturn(Optional.of(command));

        assertThatThrownBy(() -> deviceService.completeCommand(102L))
                .isInstanceOf(IllegalStateException.class);

        verify(deviceCommandRepository, never()).save(command);
    }
}
