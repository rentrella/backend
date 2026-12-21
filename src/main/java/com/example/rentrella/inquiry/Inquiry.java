package com.example.rentrella.inquiry;

import com.example.rentrella.auth.domain.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "inquiries")
@Getter
@NoArgsConstructor
public class Inquiry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_user_id")
    private User user;
    @Column(nullable = false, length = 2000)
    private String content;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    @Column(length = 2000)
    private String answer;
    private LocalDateTime answeredAt;

    public Inquiry(User user, String content) {
        this.user = user;
        this.content = content;
        this.createdAt = LocalDateTime.now();
    }

    public void complete() {
        if (completedAt != null) throw new IllegalStateException("이미 완료된 문의입니다.");
        completedAt = LocalDateTime.now();
    }

    public void answer(String answer) {
        this.answer = answer.trim();
        this.answeredAt = LocalDateTime.now();
    }
}
