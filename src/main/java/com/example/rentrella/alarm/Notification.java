package com.example.rentrella.alarm;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.umbrella.entity.Rental;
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
    @ManyToOne(fetch = FetchType.LAZY)
    private Rental rental;
    @Column(nullable = false, length = 40)
    private String type;
    @Column(nullable = false, length = 1000)
    private String message;
    @Column(name = "event_key", nullable = false, unique = true, length = 100)
    private String eventKey;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    @Column(name = "is_read", nullable = false, columnDefinition = "boolean default false")
    private boolean read;
    @Column(name = "is_deleted", nullable = false, columnDefinition = "boolean default false")
    private boolean deleted;

    public Notification(User user, String type, String message, String eventKey) {
        this(user, null, type, message, eventKey);
    }

    public Notification(User user, Rental rental, String type, String message, String eventKey) {
        this.user = user;
        this.rental = rental;
        this.type = type;
        this.message = message;
        this.eventKey = eventKey;
        this.createdAt = LocalDateTime.now();
    }

    public void markRead() {
        this.read = true;
    }

    public Long getInquiryId() {
        String prefix = switch (type) {
            case "INQUIRY_ANSWERED" -> "inquiry-answer:";
            case "INQUIRY_COMPLETED" -> "inquiry:";
            default -> null;
        };
        if (prefix == null || eventKey == null || !eventKey.startsWith(prefix)) return null;
        try {
            return Long.valueOf(eventKey.substring(prefix.length()).split(":", 2)[0]);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    public void deleteIfRead() {
        if (read) this.deleted = true;
    }
}
