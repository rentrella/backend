package com.example.rentrella.auth.service;

import com.example.rentrella.auth.domain.EmailVerificationCode;
import com.example.rentrella.auth.domain.EmailVerificationPurpose;
import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.domain.UserRole;
import com.example.rentrella.auth.dto.LoginRequest;
import com.example.rentrella.auth.dto.EmailCodeRequest;
import com.example.rentrella.auth.dto.PasswordResetRequest;
import com.example.rentrella.auth.dto.TokenResponse;
import com.example.rentrella.auth.exception.AuthException;
import com.example.rentrella.auth.repository.EmailVerificationCodeRepository;
import com.example.rentrella.auth.repository.RefreshTokenRepository;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.auth.security.JwtTokenProvider;
import com.example.rentrella.auth.security.Sha256Hash;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private EmailVerificationCodeRepository emailVerificationCodeRepository;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailCodeSender emailCodeSender;

    @Mock
    private DataGsmStudentSyncService dataGsmStudentSyncService;

    @InjectMocks
    private AuthService authService;

    private User newUser(LocalDate endBanned) {
        User user = User.builder()
                .email("user@test.com")
                .password("encoded-password")
                .name("테스트유저")
                .role(UserRole.USER)
                .build();
        ReflectionTestUtils.setField(user, "id", 1L);
        ReflectionTestUtils.setField(user, "endBanned", endBanned);
        return user;
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void 비밀번호가_없는_계정은_재설정할_수_없다(String password) {
        User user = newUser(null);
        user.changePassword(password);
        given(userRepository.findByEmailForUpdate("user@test.com")).willReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.sendPasswordResetCode(new EmailCodeRequest("user@test.com")))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThatThrownBy(() -> authService.resetPassword(new PasswordResetRequest("user@test.com", "123456", "new-password")))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(user.getPassword()).isEqualTo(password);
        verifyNoInteractions(emailVerificationCodeRepository, emailCodeSender, passwordEncoder, refreshTokenRepository);
    }

    @Test
    void 가입한_계정의_재설정_인증번호는_3분간_유효하다() {
        User user = newUser(null);
        given(userRepository.findByEmailForUpdate("user@test.com")).willReturn(Optional.of(user));
        ReflectionTestUtils.setField(authService, "emailCodeValidityMinutes", 3L);
        LocalDateTime before = LocalDateTime.now();

        authService.sendPasswordResetCode(new EmailCodeRequest("user@test.com"));

        ArgumentCaptor<EmailVerificationCode> code = ArgumentCaptor.forClass(EmailVerificationCode.class);
        ArgumentCaptor<String> sentCode = ArgumentCaptor.forClass(String.class);
        verify(emailVerificationCodeRepository).save(code.capture());
        verify(emailCodeSender).send(eq("user@test.com"), eq(EmailVerificationPurpose.PASSWORD_RESET), sentCode.capture());
        assertThat(code.getValue().getExpiresAt()).isBetween(before.plusMinutes(3), LocalDateTime.now().plusMinutes(3));
        assertThat(code.getValue().getCodeHash()).isEqualTo(Sha256Hash.value(sentCode.getValue()));
    }

    @Test
    void 인증번호는_30초_이내에_재발송하지_않는다() {
        User user = newUser(null);
        given(userRepository.findByEmailForUpdate("user@test.com")).willReturn(Optional.of(user));
        EmailVerificationCode previous = EmailVerificationCode.builder()
                .email("user@test.com").purpose(EmailVerificationPurpose.PASSWORD_RESET)
                .codeHash(Sha256Hash.value("123456")).expiresAt(LocalDateTime.now().plusMinutes(3)).build();
        ReflectionTestUtils.setField(previous, "createdAt", LocalDateTime.now().minusSeconds(5));
        given(emailVerificationCodeRepository.findFirstByEmailAndPurposeOrderByCreatedAtDescIdDesc(
                "user@test.com", EmailVerificationPurpose.PASSWORD_RESET)).willReturn(Optional.of(previous));

        assertThatThrownBy(() -> authService.sendPasswordResetCode(new EmailCodeRequest("user@test.com")))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getStatus())
                .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        verifyNoInteractions(emailCodeSender);
    }

    @Test
    void 대여금지_기간이_남아있어도_로그인이_허용된다() {
        assertLoginAllowed(newUser(LocalDate.now().plusDays(1)));
    }

    @Test
    void 대여금지_기간이_오늘까지여도_로그인이_허용된다() {
        assertLoginAllowed(newUser(LocalDate.now()));
    }

    private void assertLoginAllowed(User user) {
        given(userRepository.findByEmail("user@test.com")).willReturn(Optional.of(user));
        given(passwordEncoder.matches("password", user.getPassword())).willReturn(true);
        given(jwtTokenProvider.createAccessToken(user)).willReturn("access-token");
        given(jwtTokenProvider.createRefreshToken(user)).willReturn("refresh-token");
        given(jwtTokenProvider.getRefreshTokenValidityMs()).willReturn(1_000L);
        given(jwtTokenProvider.getAccessTokenValidityMs()).willReturn(1_000L);

        assertThat(authService.login(new LoginRequest("user@test.com", "password")).accessToken())
                .isEqualTo("access-token");
    }

    @Test
    void 대여금지_기간이_지났으면_로그인이_허용된다() {
        User user = newUser(LocalDate.now().minusDays(1));
        given(userRepository.findByEmail("user@test.com")).willReturn(Optional.of(user));
        given(passwordEncoder.matches("password", user.getPassword())).willReturn(true);
        given(jwtTokenProvider.createAccessToken(user)).willReturn("access-token");
        given(jwtTokenProvider.createRefreshToken(user)).willReturn("refresh-token");
        given(jwtTokenProvider.getRefreshTokenValidityMs()).willReturn(1_000L);
        given(jwtTokenProvider.getAccessTokenValidityMs()).willReturn(1_000L);

        TokenResponse response = authService.login(new LoginRequest("user@test.com", "password"));

        assertThat(response.accessToken()).isEqualTo("access-token");
    }

    @Test
    void 대여금지_이력이_없으면_로그인이_허용된다() {
        User user = newUser(null);
        given(userRepository.findByEmail("user@test.com")).willReturn(Optional.of(user));
        given(passwordEncoder.matches("password", user.getPassword())).willReturn(true);
        given(jwtTokenProvider.createAccessToken(any())).willReturn("access-token");
        given(jwtTokenProvider.createRefreshToken(any())).willReturn("refresh-token");
        given(jwtTokenProvider.getRefreshTokenValidityMs()).willReturn(1_000L);
        given(jwtTokenProvider.getAccessTokenValidityMs()).willReturn(1_000L);

        TokenResponse response = authService.login(new LoginRequest("user@test.com", "password"));

        assertThat(response.accessToken()).isEqualTo("access-token");
    }
}
