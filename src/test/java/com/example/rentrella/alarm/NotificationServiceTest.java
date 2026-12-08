package com.example.rentrella.alarm;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.RentalRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDateTime;
import java.util.List;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {
    @Mock NotificationRepository notifications;
    @Mock RentalRepository rentals;
    @Mock PushTokenRepository pushTokens;
    @Mock PushDeliveryRepository pushDeliveries;
    @InjectMocks NotificationService service;

    @Test
    void 일주일_넘게_반납하지_않은_사용자에게_한번_알린다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        Rental rental = new Rental(user, new Umbrella(1L, UmbrellaStatus.RENTED));
        ReflectionTestUtils.setField(rental, "id", 7L);
        ReflectionTestUtils.setField(rental, "rentedAt", LocalDateTime.now().minusDays(8));
        given(rentals.findByReturnedAtIsNullAndRentedAtBefore(any())).willReturn(List.of(rental));
        given(notifications.save(any(Notification.class))).willAnswer(invocation -> {
            Notification notification = invocation.getArgument(0);
            ReflectionTestUtils.setField(notification, "id", 9L);
            return notification;
        });

        service.createOverdueReminders();

        verify(notifications).existsByEventKey("overdue:7");
        verify(notifications).save(any(Notification.class));
    }

    @Test
    void 알림과_등록된_토큰의_푸시_작업을_함께_저장한다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        ReflectionTestUtils.setField(user, "id", 7L);
        given(notifications.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));
        given(pushTokens.findByUserId(7L)).willReturn(List.of(new PushToken(user, "registration-token")));

        service.create(user, "ADMIN_MESSAGE", "안내", "message:1");

        verify(pushDeliveries).saveAll(argThat(items -> {
            var iterator = items.iterator();
            return iterator.hasNext() && iterator.next().getToken().equals("registration-token");
        }));
    }
}
