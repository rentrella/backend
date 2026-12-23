package com.example.rentrella.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(length = 255)
    private String password;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(name = "student_number", length = 20)
    private String studentNumber;

    @Column(name = "end_banned")
    private LocalDate endBanned;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private UserRole role;

    @Column(name = "data_gsm_id", unique = true, length = 100)
    private String dataGsmId;

    private Integer grade;

    @Column(name = "class_number")
    private Integer classNumber;

    private Integer number;

    @Column(name = "registered_at")
    private Instant registeredAt;

    @Column(name = "has_borrowed_umbrella", nullable = false)
    private boolean hasBorrowedUmbrella;

    @Column(name = "notification_enabled", nullable = false)
    private boolean notificationEnabled = true;

    @Builder
    private User(String email, String password, String name, String studentNumber, String dataGsmId, UserRole role) {
        this.email = email;
        this.password = password;
        this.name = name;
        this.studentNumber = studentNumber;
        this.dataGsmId = dataGsmId;
        this.role = role == null ? UserRole.USER : role;
        this.hasBorrowedUmbrella = false;
    }

    public void changePassword(String password) {
        this.password = password;
    }

    public void changeEndBanned(LocalDate endBanned) {
        this.endBanned = endBanned;
    }

    public void borrowUmbrella() {
        this.hasBorrowedUmbrella = true;
    }

    public void returnUmbrella() {
        this.hasBorrowedUmbrella = false;
    }

    public void setNotificationsEnabled(boolean enabled) {
        this.notificationEnabled = enabled;
    }

    public static User newDataGsmStudent() {
        User user = new User();
        user.role = UserRole.USER;
        return user;
    }

    public void synchronizeStudentProfile(
            String dataGsmId,
            String name,
            String email,
            String studentNumber,
            Integer grade,
            Integer classNumber,
            Integer number
    ) {
        this.dataGsmId = dataGsmId;
        this.name = name;
        this.email = email;
        this.studentNumber = studentNumber;
        this.grade = grade;
        this.classNumber = classNumber;
        this.number = number;
    }

    public void register(String encodedPassword) {
        this.password = encodedPassword;
        if (this.registeredAt == null) {
            this.registeredAt = Instant.now();
        }
    }

    public void restoreAdminRole() {
        this.role = UserRole.ADMIN;
    }
}
