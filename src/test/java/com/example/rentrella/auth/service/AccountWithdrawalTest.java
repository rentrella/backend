package com.example.rentrella.auth.service;

import com.example.rentrella.alarm.Notification;
import com.example.rentrella.alarm.PushDelivery;
import com.example.rentrella.alarm.PushToken;
import com.example.rentrella.auth.domain.EmailVerificationCode;
import com.example.rentrella.auth.domain.EmailVerificationPurpose;
import com.example.rentrella.auth.domain.RefreshToken;
import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.domain.UserRole;
import com.example.rentrella.auth.security.JwtTokenProvider;
import com.example.rentrella.inquiry.Inquiry;
import com.example.rentrella.umbrella.entity.LossReport;
import com.example.rentrella.umbrella.entity.LossReportCategory;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.RentalLog;
import com.example.rentrella.umbrella.entity.RentalStatus;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import jakarta.persistence.EntityManager;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccountWithdrawalTest {

    @Autowired EntityManager entityManager;
    @Autowired MockMvc mockMvc;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtTokenProvider jwtTokenProvider;

    @Test
    void 서버_오류_디스패치는_인증_실패로_바뀌지_않는다() throws Exception {
        mockMvc.perform(get("/error").with(request -> {
                    request.setDispatcherType(DispatcherType.ERROR);
                    request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 500);
                    return request;
                }))
                .andExpect(status().isInternalServerError());
    }

    @Test
    void 탈퇴하면_본인의_모든_계정_기록과_토큰이_삭제된다() throws Exception {
        User user = createUser("s123@gsm.hs.kr");
        User other = createUser("s456@gsm.hs.kr");
        RetainedRecords records = createRecords(user, 101L, false);
        createRecords(other, 102L, false);
        String accessToken = jwtTokenProvider.createAccessToken(user);
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(delete("/auth/account").header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"password123\"}"))
                .andExpect(status().isNoContent());

        entityManager.clear();
        assertThat(entityManager.find(User.class, user.getId())).isNull();
        assertThat(entityManager.find(User.class, other.getId())).isNotNull();
        assertThat(count("Rental", "user.id", user.getId())).isZero();
        assertThat(count("RentalLog", "userId", user.getId())).isZero();
        assertThat(count("LossReport", "reporter.id", user.getId())).isZero();
        assertThat(count("Notification", "user.id", user.getId())).isZero();
        assertThat(count("PushDelivery", "notification.user.id", user.getId())).isZero();
        assertThat(count("PushToken", "user.id", user.getId())).isZero();
        assertThat(count("Inquiry", "user.id", user.getId())).isZero();
        assertThat(count("RefreshToken", "user.id", user.getId())).isZero();
        assertThat(count("EmailVerificationCode", "email", user.getEmail())).isZero();

        Inquiry retainedInquiry = entityManager.find(Inquiry.class, records.inquiryId());
        assertThat(retainedInquiry.getUser()).isNull();
        assertThat(retainedInquiry.getContent()).isEqualTo("문의 내용");
        assertThat(retainedInquiry.getAnswer()).isEqualTo("처리 답변");
        LossReport retainedReport = entityManager.find(LossReport.class, records.reportId());
        assertThat(retainedReport.getReporter()).isNull();
        assertThat(retainedReport.getRental()).isNull();
        assertThat(retainedReport.getDescription()).isEqualTo("분실 경위");
        assertThat(retainedReport.getReportedDeviceId()).isEqualTo(101L);

        assertThat(count("Rental", "user.id", other.getId())).isEqualTo(1);
        assertThat(count("RentalLog", "userId", other.getId())).isEqualTo(1);
        assertThat(count("LossReport", "reporter.id", other.getId())).isEqualTo(1);
        assertThat(count("Notification", "user.id", other.getId())).isEqualTo(2);
        assertThat(count("PushDelivery", "notification.user.id", other.getId())).isEqualTo(2);
        assertThat(count("PushToken", "user.id", other.getId())).isEqualTo(1);
        assertThat(count("Inquiry", "user.id", other.getId())).isEqualTo(1);
        assertThat(count("RefreshToken", "user.id", other.getId())).isEqualTo(1);
        assertThat(count("EmailVerificationCode", "email", other.getEmail())).isEqualTo(2);

        mockMvc.perform(get("/profile").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        User rejoined = createUser(user.getEmail());
        assertThat(rejoined.getId()).isNotEqualTo(user.getId());
        String newToken = jwtTokenProvider.createAccessToken(rejoined);
        mockMvc.perform(get("/inquiry/me").header("Authorization", "Bearer " + newToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/umbrella/loss-reports/me").header("Authorization", "Bearer " + newToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/admin/inquiry").header("Authorization", "Bearer " + newToken))
                .andExpect(status().isForbidden());

        User admin = User.builder().email("admin@gsm.hs.kr").name("관리자")
                .password(passwordEncoder.encode("password123")).role(UserRole.ADMIN).build();
        entityManager.persist(admin);
        String adminToken = jwtTokenProvider.createAccessToken(admin);
        mockMvc.perform(get("/admin/inquiry").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.id == " + records.inquiryId() + ")].content").value("문의 내용"));
        mockMvc.perform(get("/admin/umbrella/loss-reports").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.id == " + records.reportId() + ")].deviceId").value(101));
    }

    @Test
    void 대여_중인_회원은_탈퇴할_수_없다() throws Exception {
        User user = createUser("s123@gsm.hs.kr");
        createRecords(user, 101L, true);
        String accessToken = jwtTokenProvider.createAccessToken(user);
        entityManager.flush();

        mockMvc.perform(delete("/auth/account").header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"password123\"}"))
                .andExpect(status().isConflict());

        assertThat(entityManager.find(User.class, user.getId())).isNotNull();
        assertThat(count("Rental", "user.id", user.getId())).isEqualTo(1);
    }

    @Test
    void 인증_실패하면_회원_탈퇴를_거부한다() throws Exception {
        User user = createUser("s123@gsm.hs.kr");
        String accessToken = jwtTokenProvider.createAccessToken(user);
        entityManager.flush();

        mockMvc.perform(delete("/auth/account").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"password123\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/auth/account").header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());

        assertThat(entityManager.find(User.class, user.getId())).isNotNull();
    }

    private User createUser(String email) {
        User user = User.builder().email(email).name("학생").password(passwordEncoder.encode("password123")).build();
        entityManager.persist(user);
        return user;
    }

    private RetainedRecords createRecords(User user, Long deviceId, boolean renting) {
        Umbrella umbrella = new Umbrella(deviceId, renting ? UmbrellaStatus.RENTED : UmbrellaStatus.AVAILABLE);
        entityManager.persist(umbrella);
        Rental rental = new Rental(user, umbrella);
        if (!renting) rental.complete();
        entityManager.persist(rental);
        entityManager.persist(new RentalLog(user.getId(), deviceId, RentalStatus.BORROW));
        LossReport report = new LossReport(rental, user, "분실 경위", LossReportCategory.UMBRELLA);
        entityManager.persist(report);
        Notification notification = new Notification(user, rental, "RETURNED", "반납", "returned:" + rental.getId());
        entityManager.persist(notification);
        entityManager.persist(new PushDelivery(notification, "device-token-" + user.getId(), "delivery-" + user.getId()));
        Notification deletedNotification = new Notification(user, "INQUIRY_COMPLETED", "문의 완료", "inquiry:" + user.getId());
        deletedNotification.markRead();
        deletedNotification.deleteIfRead();
        entityManager.persist(deletedNotification);
        entityManager.persist(new PushDelivery(deletedNotification, "device-token-" + user.getId(), "delivery-" + user.getId()));
        entityManager.persist(new PushToken(user, "device-token-" + user.getId()));
        Inquiry inquiry = new Inquiry(user, "문의 내용");
        inquiry.answer("처리 답변");
        entityManager.persist(inquiry);
        entityManager.persist(RefreshToken.builder().user(user).tokenHash("refresh-" + user.getId())
                .expiresAt(LocalDateTime.now().plusDays(1)).build());
        entityManager.persist(EmailVerificationCode.builder().email(user.getEmail()).codeHash("code")
                .purpose(EmailVerificationPurpose.PASSWORD_RESET).expiresAt(LocalDateTime.now().plusMinutes(3)).build());
        entityManager.persist(EmailVerificationCode.builder().email(user.getEmail()).codeHash("signup-code")
                .purpose(EmailVerificationPurpose.SIGNUP).expiresAt(LocalDateTime.now().plusMinutes(3)).build());
        return new RetainedRecords(report.getId(), inquiry.getId());
    }

    private record RetainedRecords(Long reportId, Long inquiryId) {}

    private long count(String entity, String field, Object value) {
        return entityManager.createQuery("select count(e) from " + entity + " e where e." + field + " = :value", Long.class)
                .setParameter("value", value).getSingleResult();
    }
}
