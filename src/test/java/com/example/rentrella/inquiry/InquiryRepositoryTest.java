package com.example.rentrella.inquiry;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDateTime;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class InquiryRepositoryTest {
    @Autowired InquiryRepository inquiries;
    @Autowired UserRepository users;

    @Test
    void 완료한지_30일_지난_문의만_목록에서_제외한다() {
        User user = users.save(User.builder().email("s123@gsm.hs.kr").name("학생").build());
        Inquiry pending = inquiries.save(new Inquiry(user, "대여 오류"));
        Inquiry recent = new Inquiry(user, "잠금 오류");
        recent.complete();
        inquiries.save(recent);
        Inquiry old = new Inquiry(user, "예전 문의");
        old.complete();
        ReflectionTestUtils.setField(old, "completedAt", LocalDateTime.now().minusDays(31));
        inquiries.save(old);

        assertThat(inquiries.findByCompletedAtIsNullOrCompletedAtAfterOrUserIsNullOrderByCreatedAtDesc(LocalDateTime.now().minusDays(30)))
                .extracting(Inquiry::getContent)
                .containsExactlyInAnyOrder(pending.getContent(), recent.getContent());
    }

    @Test
    void 작성자는_완료_시기와_관계없이_자기_문의와_답변을_조회한다() {
        User owner = users.save(User.builder().email("owner@gsm.hs.kr").name("작성자").build());
        User other = users.save(User.builder().email("other@gsm.hs.kr").name("다른 사용자").build());
        Inquiry answered = new Inquiry(owner, "내 문의");
        answered.answer("확인했습니다");
        answered.complete();
        ReflectionTestUtils.setField(answered, "completedAt", LocalDateTime.now().minusDays(31));
        inquiries.save(answered);
        inquiries.save(new Inquiry(other, "다른 사람 문의"));
        inquiries.flush();

        assertThat(inquiries.findByUserIdOrderByCreatedAtDesc(owner.getId()))
                .extracting(Inquiry::getAnswer).containsExactly("확인했습니다");
    }
}
