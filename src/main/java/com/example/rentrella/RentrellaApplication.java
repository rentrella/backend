package com.example.rentrella;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class RentrellaApplication {

    public static void main(String[] args) {
        SpringApplication.run(RentrellaApplication.class, args);
    }

}
