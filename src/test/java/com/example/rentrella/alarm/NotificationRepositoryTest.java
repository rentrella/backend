package com.example.rentrella.alarm;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.RentalRepository;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class NotificationRepositoryTest {
    @Autowired NotificationRepository notifications;
    @Autowired RentalRepository rentals;
    @Autowired UmbrellaRepository umbrellas;
    @Autowired UserRepository users;

    @Test
    void 기존_알림도_읽지_않음이_기본값이고_대여_연결과_읽음이_저장된다() {
        User user = users.save(User.builder().email("alarm@gsm.hs.kr").name("학생").build());
        Umbrella umbrella = umbrellas.save(new Umbrella(9L, UmbrellaStatus.RENTED));
        Rental rental = rentals.save(new Rental(user, umbrella));
        Notification notification = notifications.save(new Notification(user, rental, "RETURNED", "반납", "returned:" + rental.getId()));
        notifications.flush();

        assertThat(notifications.findByUserIdAndReadFalseAndDeletedFalse(user.getId())).hasSize(1);
        notification.markRead();
        notifications.flush();

        Notification saved = notifications.findByIdAndUserIdAndDeletedFalse(notification.getId(), user.getId()).orElseThrow();
        assertThat(saved.isRead()).isTrue();
        assertThat(saved.getRental().getId()).isEqualTo(rental.getId());
        assertThat(notifications.findByUserIdAndReadFalseAndDeletedFalse(user.getId())).isEmpty();

        saved.deleteIfRead();
        notifications.flush();
        assertThat(notifications.findByUserIdAndDeletedFalseOrderByCreatedAtDesc(user.getId())).isEmpty();
        assertThat(notifications.existsByEventKey(saved.getEventKey())).isTrue();
    }
}
