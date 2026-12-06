package com.example.rentrella.admin;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    @Mock UserRepository users;
    @Mock UmbrellaRepository umbrellas;
    @Mock DeviceCommandRepository commands;
    @InjectMocks AdminService service;

    @Test
    void 종료일을_지정하지_않으면_7일_대여금지한다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));

        service.lockUser(3L, null);

        assertThat(user.getEndBanned()).isEqualTo(LocalDate.now().plusDays(7));
    }

    @Test
    void 관리자_개방은_기존_명령을_취소하고_OPEN_명령을_보낸다() {
        given(umbrellas.findByDeviceId(1L)).willReturn(Optional.of(new Umbrella(1L, UmbrellaStatus.AVAILABLE)));
        DeviceCommand old = new DeviceCommand(1L, CommandStatus.PENDING);
        given(commands.findAllByDeviceIdAndStatus(1L, CommandStatus.PENDING)).willReturn(List.of(old));

        service.open(1L);

        assertThat(old.getStatus()).isEqualTo(CommandStatus.CANCELLED);
        verify(commands).saveAll(List.of(old));
        org.mockito.ArgumentCaptor<DeviceCommand> captor = org.mockito.ArgumentCaptor.forClass(DeviceCommand.class);
        verify(commands).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(CommandType.OPEN);
    }
}
