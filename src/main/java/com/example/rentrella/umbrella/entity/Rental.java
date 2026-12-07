package com.example.rentrella.umbrella.entity;

import com.example.rentrella.auth.domain.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "rentals")
@Getter
@NoArgsConstructor
public class Rental {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Umbrella umbrella;
    @Column(nullable = false)
    private LocalDateTime rentedAt;
    private LocalDateTime returnedAt;
    private LocalDateTime overdueReviewedAt;
    @Column(length = 1000)
    private String overdueNote;

    public Rental(User user, Umbrella umbrella) {
        this(user, umbrella, LocalDateTime.now());
    }

    public Rental(User user, Umbrella umbrella, LocalDateTime rentedAt) {
        this.user = user;
        this.umbrella = umbrella;
        this.rentedAt = rentedAt;
    }

    public void complete() {
        completeAt(LocalDateTime.now());
    }

    public void completeAt(LocalDateTime time) {
        if (returnedAt != null) throw new IllegalStateException("이미 반납된 대여입니다.");
        returnedAt = time;
    }

    public void reviewOverdue(String note) {
        this.overdueReviewedAt = LocalDateTime.now();
        this.overdueNote = note.trim();
    }
}
