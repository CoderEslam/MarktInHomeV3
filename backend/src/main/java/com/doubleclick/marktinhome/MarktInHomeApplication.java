package com.doubleclick.marktinhome;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MarktInHomeApplication {

    public static void main(String[] args) {
        SpringApplication.run(MarktInHomeApplication.class, args);
    }
}
