package com.example.rentrella.umbrella.service;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.RentalRepository;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UmbrellaServiceTest {
    @Mock UmbrellaRepository umbrellas;
    @Mock RentalRepository rentals;
    @Mock UserRepository users;
    @Mock DeviceCommandRepository commands;
    @InjectMocks UmbrellaService service;

    private User user() {
        return User.builder().email("s123@gsm.hs.kr").name("학생").build();
    }

    @Test
    void 대여하면_사용자와_칸과_기록이_갱신된다() {
        User user = user();
        Umbrella umbrella = new Umbrella(1L, UmbrellaStatus.AVAILABLE);
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));
        given(rentals.findByUserIdAndReturnedAtIsNull(3L)).willReturn(Optional.empty());
        given(umbrellas.findByDeviceIdForUpdate(1L)).willReturn(Optional.of(umbrella));

        service.rentUmbrella(3L, 1L);

        assertThat(user.isHasBorrowedUmbrella()).isTrue();
        assertThat(umbrella.getStatus()).isEqualTo(UmbrellaStatus.RENTED);
        verify(rentals).save(any(Rental.class));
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
    void 반납하면_기록을_닫고_칸을_비운다() {
        User user = user();
        user.borrowUmbrella();
        Umbrella umbrella = new Umbrella(1L, UmbrellaStatus.RENTED);
        Rental rental = new Rental(user, umbrella);
        given(users.findByIdForUpdate(3L)).willReturn(Optional.of(user));
        given(rentals.findByUserIdAndReturnedAtIsNull(3L)).willReturn(Optional.of(rental));
        given(umbrellas.findByDeviceIdForUpdate(1L)).willReturn(Optional.of(umbrella));

        service.returnUmbrella(3L, 1L);

        assertThat(rental.getReturnedAt()).isNotNull();
        assertThat(user.isHasBorrowedUmbrella()).isFalse();
        assertThat(umbrella.getStatus()).isEqualTo(UmbrellaStatus.AVAILABLE);
        ArgumentCaptor<DeviceCommand> command = ArgumentCaptor.forClass(DeviceCommand.class);
        verify(commands).save(command.capture());
        assertThat(command.getValue().getType()).isEqualTo(CommandType.RETURN);
    }
}
