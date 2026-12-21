package com.example.rentrella.inquiry;

import java.time.LocalDateTime;

public record InquiryResponse(Long id, Long userId, String content, LocalDateTime createdAt,
                              boolean completed, LocalDateTime completedAt,
                              String answer, LocalDateTime answeredAt) {
    public static InquiryResponse of(Inquiry inquiry) {
        return new InquiryResponse(inquiry.getId(), inquiry.getUser() == null ? null : inquiry.getUser().getId(), inquiry.getContent(),
                inquiry.getCreatedAt(), inquiry.getCompletedAt() != null, inquiry.getCompletedAt(),
                inquiry.getAnswer(), inquiry.getAnsweredAt());
    }
}
