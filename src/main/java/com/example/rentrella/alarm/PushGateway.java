package com.example.rentrella.alarm;

public interface PushGateway {
    boolean available();
    void send(String token, String type, String body, Long inquiryId) throws Exception;
}
