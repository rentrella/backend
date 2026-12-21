package com.example.rentrella.auth.service;

import com.example.rentrella.auth.domain.EmailVerificationPurpose;
import com.example.rentrella.auth.exception.AuthException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class EmailCodeSender {

    private final ObjectProvider<JavaMailSender> javaMailSenderProvider;

    @Value("${app.mail.from:}")
    private String from;

    @Value("${app.auth.email-code-validity-minutes}")
    private long validityMinutes;

    public void send(String email, EmailVerificationPurpose purpose, String code) {
        JavaMailSender javaMailSender = javaMailSenderProvider.getIfAvailable();
        if (javaMailSender == null) {
            throw new AuthException(HttpStatus.SERVICE_UNAVAILABLE, "Email sender is not configured.");
        }

        try {
            String action = purpose == EmailVerificationPurpose.PASSWORD_RESET ? "비밀번호 재설정" : "회원가입";
            MimeMessage message = javaMailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(new InternetAddress(from, "Rentrella", StandardCharsets.UTF_8.name()));
            helper.setTo(email);
            helper.setSubject("[렌트렐라] " + action + " 인증번호");
            helper.setText(plainText(action, code), htmlText(action, code));
            javaMailSender.send(message);
        } catch (MailException | MessagingException | UnsupportedEncodingException exception) {
            throw new AuthException(HttpStatus.SERVICE_UNAVAILABLE, "Failed to send verification email.");
        }
    }

    private String plainText(String action, String code) {
        return "렌트렐라 " + action + " 인증번호: " + code + "\n\n"
                + "인증번호는 발급 후 " + validityMinutes + "분 동안 유효합니다.\n"
                + "본인이 요청하지 않았다면 이 메일을 무시해 주세요.";
    }

    private String htmlText(String action, String code) {
        return """
                <!doctype html>
                <html lang="ko">
                <body style="margin:0;padding:24px 12px;background:#f1f5f9;font-family:Arial,'Malgun Gothic',sans-serif;color:#172b40;">
                  <table role="presentation" align="center" width="100%%" cellspacing="0" cellpadding="0" style="max-width:480px;background:#ffffff;border:1px solid #dbe4ee;border-radius:16px;">
                    <tr><td style="padding:28px 30px;background:#173d65;border-radius:16px 16px 0 0;color:#ffffff;font-size:24px;font-weight:bold;">Rentrella</td></tr>
                    <tr><td style="padding:32px 30px;">
                      <h1 style="margin:0 0 16px;font-size:24px;line-height:1.5;">%s 인증번호</h1>
                      <p style="margin:0 0 24px;font-size:15px;line-height:1.7;">렌트렐라에서 아래 인증번호를 입력해 인증을 완료해 주세요.</p>
                      <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background:#edf5ff;border-radius:12px;">
                        <tr><td align="center" style="padding:24px 12px;font-size:32px;font-weight:bold;letter-spacing:8px;color:#173d65;">%s</td></tr>
                      </table>
                      <p style="margin:16px 0 0;text-align:center;color:#365678;font-size:14px;">유효 시간 <strong>%d분</strong></p>
                    </td></tr>
                    <tr><td style="padding:20px 30px;border-top:1px solid #dbe4ee;color:#526477;font-size:13px;line-height:1.7;">본인이 요청하지 않았다면 이 메일을 무시해 주세요.<br>렌트렐라 우산 대여 서비스</td></tr>
                  </table>
                </body>
                </html>
                """.formatted(action, code, validityMinutes);
    }
}
