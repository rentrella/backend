package com.example.rentrella.alarm;

import com.example.rentrella.auth.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import com.example.rentrella.auth.security.Sha256Hash;

@Entity
@Table(name = "push_tokens")
@Getter
@NoArgsConstructor
public class PushToken {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User user;
    @Column(nullable = false, length = 2048)
    private String token;
    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    public PushToken(User user, String token) {
        this.user = user;
        this.token = token;
        this.tokenHash = Sha256Hash.value(token);
    }

    public void assignTo(User user) { this.user = user; }
}
