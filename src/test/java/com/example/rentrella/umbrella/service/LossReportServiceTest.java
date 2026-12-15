package com.example.rentrella.umbrella.service;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.umbrella.dto.LossReportRequest;
import com.example.rentrella.umbrella.entity.LossReport;
import com.example.rentrella.umbrella.entity.LossReportCategory;
import com.example.rentrella.umbrella.entity.LossReportStatus;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.LossReportRepository;
import com.example.rentrella.umbrella.repository.RentalRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class LossReportServiceTest {
    @Mock LossReportRepository reports;
    @Mock RentalRepository rentals;
    @InjectMocks LossReportService service;

    @Test
    void 다른_사용자나_반납된_대여는_분실_신고할_수_없다() {
        Rental rental = rental();
        given(rentals.findByIdForUpdate(3L)).willReturn(Optional.of(rental));

        assertThatThrownBy(() -> service.report(8L, new LossReportRequest(3L, "분실", null)))
                .isInstanceOf(IllegalArgumentException.class);
        rental.complete();
        assertThatThrownBy(() -> service.report(7L, new LossReportRequest(3L, "분실", null)))
                .isInstanceOf(IllegalStateException.class);
        verify(reports, never()).save(any());
    }

    @Test
    void 중복_신고를_막고_관리자가_신고를_처리한다() {
        Rental rental = rental();
        given(rentals.findByIdForUpdate(3L)).willReturn(Optional.of(rental));
        given(reports.existsByRentalIdAndCategoryAndStatusNot(3L, LossReportCategory.UMBRELLA, LossReportStatus.RESOLVED))
                .willReturn(true, false);

        assertThatThrownBy(() -> service.report(7L, new LossReportRequest(3L, "분실", null)))
                .isInstanceOf(IllegalStateException.class);
        given(reports.save(any(LossReport.class))).willAnswer(invocation -> {
            LossReport report = invocation.getArgument(0);
            ReflectionTestUtils.setField(report, "id", 4L);
            return report;
        });
        var created = service.report(7L, new LossReportRequest(3L, "  분실  ", null));
        assertThat(created.description()).isEqualTo("분실");

        LossReport report = new LossReport(rental, rental.getUser(), "분실", LossReportCategory.UMBRELLA);
        ReflectionTestUtils.setField(report, "id", 4L);
        given(reports.findById(4L)).willReturn(Optional.of(report));
        var resolved = service.update(4L, LossReportStatus.RESOLVED, "회수 완료");
        assertThat(resolved.status()).isEqualTo(LossReportStatus.RESOLVED);
        assertThat(resolved.resolvedAt()).isNotNull();
        assertThatThrownBy(() -> service.update(4L, LossReportStatus.IN_PROGRESS, null))
                .isInstanceOf(IllegalStateException.class);
    }

    private Rental rental() {
        User user = User.builder().email("s7@gsm.hs.kr").name("학생").build();
        ReflectionTestUtils.setField(user, "id", 7L);
        Rental rental = new Rental(user, new Umbrella(2L, UmbrellaStatus.RENTED));
        ReflectionTestUtils.setField(rental, "id", 3L);
        return rental;
    }
}
