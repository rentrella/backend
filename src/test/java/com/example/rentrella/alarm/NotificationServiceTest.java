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
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.util.Optional;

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
        verify(notifications).save(argThat(notification -> notification.getRental() == rental));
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

    @Test
    void 대여_알림은_일정과_칸과_반납시각을_반환한다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        ReflectionTestUtils.setField(user, "id", 7L);
        LocalDateTime rentedAt = LocalDateTime.of(2026, 12, 1, 10, 0);
        Rental rental = new Rental(user, new Umbrella(3L, UmbrellaStatus.RENTED), rentedAt);
        rental.completeAt(rentedAt.plusDays(2));
        Notification notification = new Notification(user, rental, "RETURNED", "반납", "returned:2");
        given(notifications.findByUserIdAndDeletedFalseOrderByCreatedAtDesc(7L)).willReturn(List.of(notification));

        AlarmResponse.RentalDetails response = (AlarmResponse.RentalDetails) service.forUser(7L).getFirst();

        assertThat(response.rentedAt()).isEqualTo(rentedAt);
        assertThat(response.deviceId()).isEqualTo(3L);
        assertThat(response.dueAt()).isEqualTo(rentedAt.plusDays(7));
        assertThat(response.returnedAt()).isEqualTo(rentedAt.plusDays(2));
        assertThat(response.read()).isFalse();
    }

    @Test
    void 기존_수동_연체_알림은_eventKey로_대여를_찾는다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        ReflectionTestUtils.setField(user, "id", 7L);
        Rental rental = new Rental(user, new Umbrella(3L, UmbrellaStatus.RENTED));
        Notification notification = new Notification(user, "OVERDUE", "연체", "overdue-manual:2:uuid");
        given(notifications.findByUserIdAndDeletedFalseOrderByCreatedAtDesc(7L)).willReturn(List.of(notification));
        given(rentals.findById(2L)).willReturn(Optional.of(rental));

        AlarmResponse.RentalDetails response = (AlarmResponse.RentalDetails) service.forUser(7L).getFirst();

        assertThat(response.deviceId()).isEqualTo(3L);
        assertThat(response.returnedAt()).isNull();
    }

    @Test
    void 기존_자동_연체_알림도_대여를_찾고_다른_사용자_대여는_연결하지_않는다() {
        User owner = User.builder().email("owner@gsm.hs.kr").name("소유자").build();
        User viewer = User.builder().email("viewer@gsm.hs.kr").name("조회자").build();
        ReflectionTestUtils.setField(owner, "id", 8L);
        ReflectionTestUtils.setField(viewer, "id", 7L);
        Rental rental = new Rental(owner, new Umbrella(3L, UmbrellaStatus.RENTED));
        Notification notification = new Notification(viewer, "OVERDUE", "연체", "overdue:2");
        given(notifications.findByUserIdAndDeletedFalseOrderByCreatedAtDesc(7L)).willReturn(List.of(notification));
        given(rentals.findById(2L)).willReturn(Optional.of(rental));

        AlarmResponse.RentalDetails response = (AlarmResponse.RentalDetails) service.forUser(7L).getFirst();

        assertThat(response.deviceId()).isNull();
        assertThat(response.dueAt()).isNull();
    }

    @Test
    void 다른_사용자의_알림은_읽을_수_없다() {
        assertThatThrownBy(() -> service.markRead(7L, 9L)).isInstanceOf(IllegalArgumentException.class);
        verify(notifications).findByIdAndUserIdAndDeletedFalse(9L, 7L);
    }

    @Test
    void 일반_알림에는_대여_상세가_없다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        ReflectionTestUtils.setField(user, "id", 7L);
        given(notifications.findByUserIdAndDeletedFalseOrderByCreatedAtDesc(7L))
                .willReturn(List.of(new Notification(user, "ADMIN_MESSAGE", "안내", "message:1")));

        assertThat(service.forUser(7L).getFirst()).isInstanceOf(AlarmResponse.Common.class);
    }

    @Test
    void 문의_알림에는_알림_ID와_문의_ID가_포함된다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        Notification answered = new Notification(user, "INQUIRY_ANSWERED", "답변", "inquiry-answer:42:uuid");
        ReflectionTestUtils.setField(answered, "id", 9L);
        Notification completed = new Notification(user, "INQUIRY_COMPLETED", "완료", "inquiry:42");
        Notification invalid = new Notification(user, "INQUIRY_ANSWERED", "답변", "inquiry-answer:invalid:uuid");
        given(notifications.findByUserIdAndDeletedFalseOrderByCreatedAtDesc(7L))
                .willReturn(List.of(answered, completed, invalid));

        List<AlarmResponse> response = service.forUser(7L);

        AlarmResponse.InquiryDetails answer = (AlarmResponse.InquiryDetails) response.getFirst();
        assertThat(answer.id()).isEqualTo(9L);
        assertThat(answer.inquiryId()).isEqualTo(42L);
        assertThat(((AlarmResponse.InquiryDetails) response.get(1)).inquiryId()).isEqualTo(42L);
        assertThat(((AlarmResponse.InquiryDetails) response.get(2)).inquiryId()).isNull();
    }

    @Test
    void 본인_알림만_개별_및_전체_읽음_처리한다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        Notification first = new Notification(user, "ADMIN_MESSAGE", "안내", "message:1");
        Notification second = new Notification(user, "INQUIRY_COMPLETED", "완료", "inquiry:1");
        given(notifications.findByIdAndUserIdAndDeletedFalse(9L, 7L)).willReturn(Optional.of(first));
        given(notifications.findByUserIdAndReadFalseAndDeletedFalse(7L)).willReturn(List.of(second));

        service.markRead(7L, 9L);
        service.markAllRead(7L);

        assertThat(first.isRead()).isTrue();
        assertThat(second.isRead()).isTrue();
    }

    @Test
    void 읽은_알림_삭제는_본인_알림만_목록에서_숨긴다() {
        User user = User.builder().email("s123@gsm.hs.kr").name("학생").build();
        Notification read = new Notification(user, "ADMIN_MESSAGE", "안내", "message:1");
        read.markRead();
        Notification unread = new Notification(user, "ADMIN_MESSAGE", "새 안내", "message:2");
        given(notifications.findByUserIdAndReadTrueAndDeletedFalse(7L)).willReturn(List.of(read));

        service.deleteRead(7L);

        assertThat(read.isDeleted()).isTrue();
        assertThat(unread.isDeleted()).isFalse();
        verify(notifications).findByUserIdAndReadTrueAndDeletedFalse(7L);
    }
}
