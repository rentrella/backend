package com.example.rentrella.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
public class FirebaseConfig {
    @Bean
    @ConditionalOnProperty(name = "app.push.enabled", havingValue = "true")
    public FirebaseMessaging firebaseMessaging(@Value("${app.push.credentials-file:}") String credentialsFile) throws IOException {
        GoogleCredentials credentials;
        if (credentialsFile.isBlank()) {
            credentials = GoogleCredentials.getApplicationDefault();
        } else {
            try (var stream = Files.newInputStream(Path.of(credentialsFile))) {
                credentials = GoogleCredentials.fromStream(stream);
            }
        }
        FirebaseApp app = FirebaseApp.getApps().stream()
                .filter(existing -> "rentrella".equals(existing.getName()))
                .findFirst()
                .orElseGet(() -> FirebaseApp.initializeApp(
                        FirebaseOptions.builder().setCredentials(credentials).build(), "rentrella"));
        return FirebaseMessaging.getInstance(app);
    }
}
