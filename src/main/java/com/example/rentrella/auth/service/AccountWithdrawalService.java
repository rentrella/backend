package com.example.rentrella.auth.service;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.domain.UserRole;
import com.example.rentrella.auth.domain.WithdrawnAdmin;
import com.example.rentrella.auth.exception.AuthException;
import com.example.rentrella.auth.repository.AccountWithdrawalRepository;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.auth.repository.WithdrawnAdminRepository;
import com.example.rentrella.umbrella.repository.RentalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AccountWithdrawalService {

    private final UserRepository users;
    private final RentalRepository rentals;
    private final AccountWithdrawalRepository withdrawalRepository;
    private final PasswordEncoder passwordEncoder;
    private final WithdrawnAdminRepository withdrawnAdmins;

    @Transactional
    public void withdraw(Long userId, String password) {
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED, "Invalid account."));
        if (!StringUtils.hasText(user.getPassword()) || !passwordEncoder.matches(password, user.getPassword())) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "Invalid password.");
        }
        if (user.isHasBorrowedUmbrella() || rentals.existsByUserIdAndReturnedAtIsNull(userId)) {
            throw new AuthException(HttpStatus.CONFLICT, "Return your umbrella before withdrawing.");
        }

        if (user.getRole() == UserRole.ADMIN) {
            withdrawnAdmins.saveAndFlush(new WithdrawnAdmin(user.getEmail()));
        }
        withdrawalRepository.deleteAccountRecords(userId, user.getEmail());
        users.deleteById(userId);
        users.flush();
    }
}
