package com.projectsky.payment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.retry.annotation.EnableRetry;

@SpringBootApplication
@EnableRetry
public class PaymentProcessingEmulatorApplication {
    public static void main(String[] args) {
        SpringApplication.run(PaymentProcessingEmulatorApplication.class, args);
    }
}
