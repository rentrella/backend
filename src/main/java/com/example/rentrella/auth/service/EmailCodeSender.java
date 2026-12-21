package com.example.rentrella.auth.service;

import com.example.rentrella.auth.domain.EmailVerificationPurpose;
import com.example.rentrella.auth.exception.AuthException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EmailCodeSender {

    private final ObjectProvider<JavaMailSender> javaMailSenderProvider;

    @Value("${app.mail.from:}")
    private String from;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${app.mail.message-id-domain:rentrella.https.gsmsv.site}")
    private String messageIdDomain;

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
            String encoding = StandardCharsets.UTF_8.name();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, encoding);
            InternetAddress sender = new InternetAddress(senderAddress(), "Rentrella", encoding);
            sender.validate();
            helper.setFrom(sender);
            helper.setTo(email);
            helper.setSubject("[렌트렐라] " + action + " 인증번호");

            MimeBodyPart plain = new MimeBodyPart();
            plain.setText(plainText(action, code), encoding, "plain");
            MimeBodyPart html = new MimeBodyPart();
            html.setText(htmlText(action, code), encoding, "html");
            MimeMultipart alternatives = new MimeMultipart("alternative");
            alternatives.addBodyPart(plain);
            alternatives.addBodyPart(html);
            message.setContent(alternatives);
            message.setHeader("Message-ID", "<" + UUID.randomUUID() + "@" + messageIdDomain + ">");
            javaMailSender.send(message);
        } catch (MailException | MessagingException | UnsupportedEncodingException exception) {
            throw new AuthException(HttpStatus.SERVICE_UNAVAILABLE, "Failed to send verification email.");
        }
    }

    private String senderAddress() {
        // Existing deployments may still have the old example address in MAIL_FROM.
        if (!StringUtils.hasText(from) || "no-reply@rentrella.local".equalsIgnoreCase(from.trim())) {
            return mailUsername.trim();
        }
        return from.trim();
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
                <body style="margin:0;padding:24px 12px;background:#f0f8fe;font-family:Arial,'Malgun Gothic',sans-serif;color:#172b40;">
                  <table role="presentation" align="center" width="100%%" cellspacing="0" cellpadding="0" style="max-width:480px;background:#ffffff;border:1px solid #cde5f6;border-radius:16px;">
                    <tr><td style="padding:28px 30px;background:#5DAEEA;border-radius:16px 16px 0 0;color:#16334a;font-size:24px;font-weight:bold;">Rentrella</td></tr>
                    <tr><td style="padding:32px 30px;">
                      <h1 style="margin:0 0 16px;font-size:24px;line-height:1.5;">%s 인증번호</h1>
                      <p style="margin:0 0 24px;font-size:15px;line-height:1.7;">렌트렐라에서 아래 인증번호를 입력해 인증을 완료해 주세요.</p>
                      <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background:#eaf6fe;border:1px solid #5DAEEA;border-radius:12px;">
                        <tr><td align="center" style="padding:24px 12px;font-size:32px;font-weight:bold;letter-spacing:8px;color:#16334a;">%s</td></tr>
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
