package com.example.rentrella.alarm;

import com.example.rentrella.auth.domain.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.List;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PushDispatchServiceTest {
    @Mock NotificationRepository notifications;
    @Mock PushTokenRepository tokens;
    @Mock PushDeliveryRepository deliveries;
    @Mock PushGateway gateway;
    @InjectMocks PushDispatchService service;

    @Test
    void 등록된_사용자에게만_푸시를_보낸다() throws Exception {
        User user = user(7L);
        Notification notification = new Notification(user, "OVERDUE", "반납해 주세요", "overdue:3");
        PushDelivery delivery = new PushDelivery(notification, "token-1", "hash");
        given(gateway.available()).willReturn(true);
        given(deliveries.findTop100ByStatusAndAttemptsLessThanOrderByIdAsc(PushDeliveryStatus.PENDING, 5))
                .willReturn(List.of(delivery));
        given(tokens.findByTokenHash("hash")).willReturn(Optional.of(new PushToken(user, "token-1")));

        service.dispatchPending();

        verify(gateway).send("token-1", "OVERDUE", "반납해 주세요", null);
        assertThat(delivery.getStatus()).isEqualTo(PushDeliveryStatus.SENT);
    }

    @Test
    void 등록_해제된_토큰은_발송하지_않는다() throws Exception {
        Notification notification = new Notification(user(7L), "OVERDUE", "반납해 주세요", "overdue:3");
        PushDelivery delivery = new PushDelivery(notification, "old-token", "hash");
        given(gateway.available()).willReturn(true);
        given(deliveries.findTop100ByStatusAndAttemptsLessThanOrderByIdAsc(PushDeliveryStatus.PENDING, 5))
                .willReturn(List.of(delivery));
        given(tokens.findByTokenHash("hash")).willReturn(Optional.empty());

        service.dispatchPending();

        verify(gateway, never()).send("old-token", "OVERDUE", "반납해 주세요", null);
        assertThat(delivery.getStatus()).isEqualTo(PushDeliveryStatus.FAILED);
    }

    @Test
    void 문의_답변_푸시에_문의_ID를_전달한다() throws Exception {
        User user = user(7L);
        Notification notification = new Notification(user, "INQUIRY_ANSWERED", "답변", "inquiry-answer:42:uuid");
        PushDelivery delivery = new PushDelivery(notification, "token-1", "hash");
        given(gateway.available()).willReturn(true);
        given(deliveries.findTop100ByStatusAndAttemptsLessThanOrderByIdAsc(PushDeliveryStatus.PENDING, 5))
                .willReturn(List.of(delivery));
        given(tokens.findByTokenHash("hash")).willReturn(Optional.of(new PushToken(user, "token-1")));

        service.dispatchPending();

        verify(gateway).send("token-1", "INQUIRY_ANSWERED", "답변", 42L);
        assertThat(delivery.getStatus()).isEqualTo(PushDeliveryStatus.SENT);
    }

    private User user(Long id) {
        User user = User.builder().email("s7@gsm.hs.kr").name("학생").build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
