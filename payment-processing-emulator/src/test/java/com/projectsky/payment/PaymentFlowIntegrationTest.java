package com.projectsky.payment;

import com.projectsky.payment.api.dto.CreatePaymentRequest;
import com.projectsky.payment.api.dto.CreatePaymentResponse;
import com.projectsky.payment.api.dto.PaymentStatusResponse;
import com.projectsky.payment.domain.TransactionState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class PaymentFlowIntegrationTest {

    @Container
    @SuppressWarnings("resource") // lifecycle managed by @Testcontainers
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("payments")
            .withUsername("payments")
            .withPassword("payments");

    @Container
    @SuppressWarnings("resource") // lifecycle managed by @Testcontainers
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-alpine");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.rabbitmq.host", rabbit::getHost);
        registry.add("spring.rabbitmq.port", rabbit::getAmqpPort);
        // Large modulo so virtually no UUID hash lands on 0 mod N — ensures success path
        registry.add("app.processing.failure-modulo", () -> "1000003");
        registry.add("app.processing.backoff-delay-ms", () -> "100");
    }

    @Autowired
    TestRestTemplate restTemplate;

    @Test
    void createPayment_processedSuccessfully() {
        CreatePaymentRequest req = new CreatePaymentRequest(
                "merchant-001",
                new BigDecimal("49.99"),
                "USD",
                "Integration test purchase"
        );

        ResponseEntity<CreatePaymentResponse> createResp =
                restTemplate.postForEntity("/payments", req, CreatePaymentResponse.class);

        assertThat(createResp.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        CreatePaymentResponse body = Objects.requireNonNull(createResp.getBody());
        assertThat(body.transactionId()).isNotNull();
        assertThat(body.state()).isEqualTo(TransactionState.PENDING);

        await().atMost(15, TimeUnit.SECONDS).pollInterval(500, TimeUnit.MILLISECONDS)
                .untilAsserted(() -> {
                    ResponseEntity<PaymentStatusResponse> statusResp = restTemplate.getForEntity(
                            "/payments/" + body.transactionId(), PaymentStatusResponse.class);
                    assertThat(statusResp.getStatusCode()).isEqualTo(HttpStatus.OK);
                    PaymentStatusResponse status = Objects.requireNonNull(statusResp.getBody());
                    assertThat(status.state()).isEqualTo(TransactionState.SUCCESS);
                });
    }

    @Test
    void getPayment_unknownId_returns404() {
        ResponseEntity<String> resp = restTemplate.getForEntity(
                "/payments/00000000-0000-0000-0000-000000000000", String.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createPayment_invalidRequest_returns400() {
        CreatePaymentRequest req = new CreatePaymentRequest("", null, "US", "");
        ResponseEntity<String> resp = restTemplate.postForEntity("/payments", req, String.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
