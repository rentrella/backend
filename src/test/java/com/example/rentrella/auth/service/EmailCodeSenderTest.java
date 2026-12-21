package com.example.rentrella.auth.service;

import com.example.rentrella.auth.domain.EmailVerificationPurpose;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailCodeSenderTest {

    @Test
    @SuppressWarnings("unchecked")
    void 이전_기본_발신_주소를_SMTP_계정으로_대체하고_HTML과_텍스트를_보낸다() throws Exception {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        JavaMailSender mailSender = mock(JavaMailSender.class);
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(provider.getIfAvailable()).thenReturn(mailSender);
        when(mailSender.createMimeMessage()).thenReturn(message);

        EmailCodeSender sender = new EmailCodeSender(provider);
        ReflectionTestUtils.setField(sender, "from", "no-reply@rentrella.local");
        ReflectionTestUtils.setField(sender, "mailUsername", "verified@gmail.com");
        ReflectionTestUtils.setField(sender, "messageIdDomain", "rentrella.https.gsmsv.site");
        ReflectionTestUtils.setField(sender, "validityMinutes", 3L);

        sender.send("s123@gsm.hs.kr", EmailVerificationPurpose.PASSWORD_RESET, "123456");
        assertThat(message.getMessageID()).matches("<[^@]+@rentrella\\.https\\.gsmsv\\.site>");
        message.saveChanges();

        verify(mailSender).send(message);
        assertThat(((InternetAddress) message.getFrom()[0]).getAddress()).isEqualTo("verified@gmail.com");
        assertThat(message.getSubject()).contains("비밀번호 재설정");
        assertThat(message.isMimeType("multipart/alternative")).isTrue();
        MimeMultipart parts = (MimeMultipart) message.getContent();
        assertThat(parts.getCount()).isEqualTo(2);
        assertThat(parts.getBodyPart(0).isMimeType("text/plain")).isTrue();
        assertThat(parts.getBodyPart(0).getContent().toString()).contains("123456", "3분");
        assertThat(parts.getBodyPart(1).isMimeType("text/html")).isTrue();
        assertThat(parts.getBodyPart(1).getContent().toString()).contains("#5DAEEA", "123456", "3분");
    }
}
