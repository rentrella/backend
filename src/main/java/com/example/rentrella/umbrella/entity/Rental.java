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

    public Rental(User user, Umbrella umbrella) {
        this.user = user;
        this.umbrella = umbrella;
        this.rentedAt = LocalDateTime.now();
    }

    public void complete() {
        if (returnedAt != null) throw new IllegalStateException("이미 반납된 대여입니다.");
        returnedAt = LocalDateTime.now();
    }
}
