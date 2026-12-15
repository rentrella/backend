package com.example.rentrella.umbrella.service;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.umbrella.dto.LossReportRequest;
import com.example.rentrella.umbrella.dto.LossReportResponse;
import com.example.rentrella.umbrella.entity.LossReportCategory;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.RentalRepository;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(LossReportService.class)
class LossReportCategoriesTest {
    @Autowired LossReportService service;
    @Autowired UserRepository users;
    @Autowired RentalRepository rentals;
    @Autowired UmbrellaRepository umbrellas;
    @Autowired EntityManager entityManager;

    @Test
    void 대여_건별로_우산과_키를_신고하고_관리자만_신고자_정보를_조회한다() {
        User user = users.save(User.builder().name("테스트 학생")
                .studentNumber("2201").email("student@example.com").build());
        Umbrella umbrella = umbrellas.save(new Umbrella(2L, UmbrellaStatus.RENTED));
        Rental rental = rentals.save(new Rental(user, umbrella));
        Long rentalId = rental.getId();
        Long userId = user.getId();

        // 카테고리 없이 저장된 기존 신고에 적용되는 DB 기본값을 확인한다.
        entityManager.createNativeQuery("""
                insert into umbrella_loss_reports (rental_id, reporter_user_id, description, status, created_at)
                values (:rentalId, :userId, '기존 신고', 'OPEN', current_timestamp)
                """)
                .setParameter("rentalId", rentalId)
                .setParameter("userId", userId)
                .executeUpdate();
        var keyReport = service.report(userId, new LossReportRequest(rentalId, "키 분실", LossReportCategory.KEY));
        entityManager.flush();
        entityManager.clear();

        assertThat(keyReport.category()).isEqualTo(LossReportCategory.KEY);
        assertThat(keyReport.reporter()).isNull();
        assertThat(service.forUser(userId)).hasSize(2).allSatisfy(report -> assertThat(report.reporter()).isNull());
        assertThat(service.all(null)).hasSize(2);
        assertThat(service.all(LossReportCategory.UMBRELLA)).singleElement().satisfies(report -> {
            assertThat(report.description()).isEqualTo("기존 신고");
            assertThat(report.category()).isEqualTo(LossReportCategory.UMBRELLA);
        });
        assertThat(service.all(LossReportCategory.KEY)).singleElement().satisfies(report -> {
            assertThat(report.id()).isEqualTo(keyReport.id());
            assertThat(report.reporter()).isEqualTo(
                    new LossReportResponse.Reporter("테스트 학생", "2201", "student@example.com"));
        });
        assertThatThrownBy(() -> service.report(userId, new LossReportRequest(rentalId, "중복", null)))
                .isInstanceOf(IllegalStateException.class);
    }
}
