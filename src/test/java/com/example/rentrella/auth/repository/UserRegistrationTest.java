package com.example.rentrella.auth.repository;

import com.example.rentrella.auth.domain.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class UserRegistrationTest {
    @Autowired UserRepository users;
    @Autowired EntityManager entityManager;

    @Test
    void 가입할_때만_가입일이_기록되고_기존_빈_값은_유지된다() {
        User user = users.saveAndFlush(User.builder()
                .name("학생")
                .email("s123@gsm.hs.kr")
                .build());
        Long id = user.getId();
        entityManager.clear();

        User studentBeforeSignup = users.findById(id).orElseThrow();
        assertThat(studentBeforeSignup.getRegisteredAt()).isNull();

        Instant before = Instant.now();
        studentBeforeSignup.register("encoded-password");
        users.flush();
        entityManager.clear();

        User registeredUser = users.findById(id).orElseThrow();
        assertThat(registeredUser.getRegisteredAt()).isBetween(before.minusSeconds(1), Instant.now().plusSeconds(1));

        Instant registeredAt = registeredUser.getRegisteredAt();
        registeredUser.register("another-encoded-password");
        assertThat(registeredUser.getRegisteredAt()).isEqualTo(registeredAt);
    }
}
