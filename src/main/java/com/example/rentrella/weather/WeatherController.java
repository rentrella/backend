package com.example.rentrella.weather;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

@RestController
public class WeatherController {
    private final RestClient weatherClient = RestClient.create("https://api.open-meteo.com");

    @Value("${app.weather.latitude:35.1595}")
    private double latitude;
    @Value("${app.weather.longitude:126.8526}")
    private double longitude;

    @GetMapping("/weather")
    public ResponseEntity<?> current() {
        try {
            Map<?, ?> response = weatherClient.get().uri(uri -> uri.path("/v1/forecast")
                    .queryParam("latitude", latitude)
                    .queryParam("longitude", longitude)
                    .queryParam("current", "temperature_2m,precipitation,weather_code")
                    .queryParam("timezone", "Asia/Seoul").build()).retrieve().body(Map.class);
            if (response == null || !response.containsKey("current")) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "날씨 응답이 비어 있습니다.");
            }
            return ResponseEntity.ok(response.get("current"));
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "날씨 서비스를 사용할 수 없습니다.", exception);
        }
    }
}
