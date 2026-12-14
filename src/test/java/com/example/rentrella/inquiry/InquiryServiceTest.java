package com.example.rentrella.inquiry;

import com.example.rentrella.alarm.NotificationService;
import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class InquiryServiceTest {
    @Mock InquiryRepository inquiries;
    @Mock UserRepository users;
    @Mock NotificationService notifications;
    @InjectMocks InquiryService service;

    @Test
    void 답변은_완료와_별개로_저장되고_작성자에게_알림이_간다() {
        User user = User.builder().email("student@gsm.hs.kr").name("학생").build();
        ReflectionTestUtils.setField(user, "id", 3L);
        Inquiry inquiry = new Inquiry(user, "우산이 안 열립니다");
        ReflectionTestUtils.setField(inquiry, "id", 7L);
        given(inquiries.findById(7L)).willReturn(Optional.of(inquiry));
        given(inquiries.findByUserIdOrderByCreatedAtDesc(3L)).willReturn(List.of(inquiry));

        InquiryResponse response = service.answer(7L, "  기기를 확인했습니다.  ");

        assertThat(response.answer()).isEqualTo("기기를 확인했습니다.");
        assertThat(response.answeredAt()).isNotNull();
        assertThat(response.completed()).isFalse();
        assertThat(service.forUser(3L)).containsExactly(response);
        verify(notifications).create(eq(user), eq("INQUIRY_ANSWERED"),
                eq("문의에 답변이 등록되었습니다."), startsWith("inquiry-answer:7:"));

        service.answer(7L, "기기를 확인했습니다.");
        verify(notifications, times(1)).create(eq(user), eq("INQUIRY_ANSWERED"),
                eq("문의에 답변이 등록되었습니다."), startsWith("inquiry-answer:7:"));

        service.complete(7L);
        assertThat(inquiry.getCompletedAt()).isNotNull();
        assertThat(inquiry.getAnswer()).isEqualTo("기기를 확인했습니다.");

        service.answer(7L, "처리 결과를 확인해 주세요.");
        assertThat(inquiry.getAnswer()).isEqualTo("처리 결과를 확인해 주세요.");
        assertThat(inquiry.getCompletedAt()).isNotNull();
        verify(notifications, times(2)).create(eq(user), eq("INQUIRY_ANSWERED"),
                eq("문의에 답변이 등록되었습니다."), startsWith("inquiry-answer:7:"));
    }

    @Test
    void 내_문의_조회는_작성자_ID로만_검색한다() {
        service.forUser(3L);
        verify(inquiries).findByUserIdOrderByCreatedAtDesc(3L);
    }
}
