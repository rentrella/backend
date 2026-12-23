package com.example.rentrella.auth.domain;

import com.example.rentrella.auth.security.Sha256Hash;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.Locale;

@Entity
@Table(name = "withdrawn_admins")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WithdrawnAdmin {

    @Id
    @Column(name = "email_hash", length = 64)
    private String emailHash;

    public WithdrawnAdmin(String email) {
        this.emailHash = emailHash(email);
    }

    public static String emailHash(String email) {
        return Sha256Hash.value(email.toLowerCase(Locale.ROOT));
    }
}
