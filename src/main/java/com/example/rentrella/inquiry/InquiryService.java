package com.example.rentrella.inquiry;

import com.example.rentrella.alarm.NotificationService;
import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InquiryService {
    private final InquiryRepository inquiries;
    private final UserRepository users;
    private final NotificationService notifications;

    @Transactional
    public Map<String, Object> create(Long userId, InquiryRequest request) {
        User user = users.findById(userId).orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        Inquiry inquiry = inquiries.save(new Inquiry(user, request.content().trim()));
        return Map.of("id", inquiry.getId(), "status", "pending");
    }

    @Transactional(readOnly = true)
    public List<InquiryResponse> visible() {
        return inquiries.findByCompletedAtIsNullOrCompletedAtAfterOrUserIsNullOrderByCreatedAtDesc(LocalDateTime.now().minusDays(30))
                .stream().map(InquiryResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public List<InquiryResponse> forUser(Long userId) {
        return inquiries.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(InquiryResponse::of).toList();
    }

    @Transactional
    public InquiryResponse answer(Long id, String content) {
        Inquiry inquiry = inquiries.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("문의를 찾을 수 없습니다."));
        if (content.trim().equals(inquiry.getAnswer())) return InquiryResponse.of(inquiry);
        inquiry.answer(content);
        if (inquiry.getUser() != null) {
            notifications.create(inquiry.getUser(), "INQUIRY_ANSWERED", "문의에 답변이 등록되었습니다.",
                    "inquiry-answer:" + id + ":" + java.util.UUID.randomUUID());
        }
        return InquiryResponse.of(inquiry);
    }

    @Transactional
    public void complete(Long id) {
        Inquiry inquiry = inquiries.findById(id).orElseThrow(() -> new IllegalArgumentException("문의를 찾을 수 없습니다."));
        inquiry.complete();
        if (inquiry.getUser() != null) {
            notifications.create(inquiry.getUser(), "INQUIRY_COMPLETED", "문의 처리가 완료되었습니다.", "inquiry:" + id);
        }
    }
}
