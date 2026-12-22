package com.example.rentrella.alarm;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.Notification;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FirebasePushGateway implements PushGateway {
    private final ObjectProvider<FirebaseMessaging> messaging;

    @Override
    public boolean available() { return messaging.getIfAvailable() != null; }

    @Override
    public void send(String token, String type, String body, Long inquiryId) throws Exception {
        FirebaseMessaging client = messaging.getIfAvailable();
        if (client == null) throw new IllegalStateException("푸시 발송이 설정되지 않았습니다.");
        Message.Builder message = Message.builder().setToken(token)
                .setNotification(Notification.builder().setTitle("렌트렐라 알림").setBody(body).build())
                .putData("type", type);
        if (inquiryId != null) {
            message.putData("inquiryId", inquiryId.toString());
        }
        client.send(message.build());
    }
}
