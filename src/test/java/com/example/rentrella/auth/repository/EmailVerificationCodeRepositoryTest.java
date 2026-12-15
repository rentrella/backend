package com.example.rentrella.auth.repository;

import com.example.rentrella.auth.domain.EmailVerificationCode;
import com.example.rentrella.auth.domain.EmailVerificationPurpose;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class EmailVerificationCodeRepositoryTest {

    @Autowired EmailVerificationCodeRepository codes;
    @Autowired EntityManager entityManager;

    @Test
    void 같은_이메일과_목적의_인증_코드_중_최신_한_건만_잠근다() {
        String email = "student@example.com";
        LocalDateTime latestTime = LocalDateTime.of(2026, 1, 1, 12, 0);
        LocalDateTime olderTime = latestTime.minusMinutes(1);
        saveCode(email, EmailVerificationPurpose.SIGNUP, olderTime);
        saveCode(email, EmailVerificationPurpose.SIGNUP, latestTime);
        Long expectedId = saveCode(email, EmailVerificationPurpose.SIGNUP, latestTime);
        saveCode(email, EmailVerificationPurpose.SIGNUP, olderTime);
        saveCode(email, EmailVerificationPurpose.PASSWORD_RESET, latestTime.plusMinutes(1));
        saveCode("another@example.com", EmailVerificationPurpose.SIGNUP, latestTime.plusMinutes(1));
        entityManager.clear();

        EmailVerificationCode latest = codes
                .findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(email, EmailVerificationPurpose.SIGNUP)
                .orElseThrow();

        assertThat(latest.getId()).isEqualTo(expectedId);
        assertThat(entityManager.getLockMode(latest)).isEqualTo(LockModeType.PESSIMISTIC_WRITE);
    }

    private Long saveCode(String email, EmailVerificationPurpose purpose, LocalDateTime createdAt) {
        EmailVerificationCode code = codes.saveAndFlush(EmailVerificationCode.builder()
                .email(email)
                .purpose(purpose)
                .codeHash("test-code-hash")
                .expiresAt(createdAt.plusMinutes(10))
                .build());
        entityManager.createQuery("update EmailVerificationCode c set c.createdAt = :createdAt where c.id = :id")
                .setParameter("createdAt", createdAt)
                .setParameter("id", code.getId())
                .executeUpdate();
        return code.getId();
    }
}
