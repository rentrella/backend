package com.example.rentrella.alarm;

import com.example.rentrella.auth.domain.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications", uniqueConstraints = @UniqueConstraint(columnNames = "event_key"))
@Getter
@NoArgsConstructor
public class Notification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User user;
    @Column(nullable = false, length = 40)
    private String type;
    @Column(nullable = false, length = 1000)
    private String message;
    @Column(name = "event_key", nullable = false, unique = true, length = 100)
    private String eventKey;
    @Column(nullable = false)
    private LocalDateTime createdAt;

    public Notification(User user, String type, String message, String eventKey) {
        this.user = user;
        this.type = type;
        this.message = message;
        this.eventKey = eventKey;
        this.createdAt = LocalDateTime.now();
    }
}
