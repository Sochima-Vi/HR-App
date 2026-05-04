package com.projectsky.payment.service;

import com.projectsky.payment.messaging.PaymentMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentProcessor {

    private final PaymentService paymentService;
    private final RabbitTemplate rabbitTemplate;

    // Self-reference through the proxy so @Retryable/@Recover intercept correctly.
    // @Lazy breaks the circular dependency during context startup.
    @Autowired
    @Lazy
    private PaymentProcessor self;

    @Value("${app.messaging.dlx}")
    private String deadLetterExchange;

    @Value("${app.messaging.dlq-routing-key}")
    private String deadLetterRoutingKey;

    @Value("${app.processing.failure-modulo:4}")
    private int failureModulo;

    @RabbitListener(queues = "${app.messaging.queue}")
    public void onPaymentMessage(PaymentMessage message) {
        self.process(message);
    }

    @Retryable(
            retryFor = RuntimeException.class,
            maxAttemptsExpression = "${app.processing.max-attempts:3}",
            backoff = @Backoff(
                    delayExpression = "${app.processing.backoff-delay-ms:1000}",
                    multiplierExpression = "${app.processing.backoff-multiplier:2.0}"
            )
    )
    public void process(PaymentMessage message) {
        paymentService.incrementRetry(message.transactionId());

        int deterministic = Math.abs(message.transactionId().hashCode());
        boolean shouldFail = (deterministic % failureModulo) == 0;

        log.info("payment_processing transactionId={} shouldFail={}", message.transactionId(), shouldFail);

        if (shouldFail) {
            throw new RuntimeException("Simulated processor failure");
        }

        paymentService.markSuccess(message.transactionId());
    }

    @Recover
    public void recover(RuntimeException ex, PaymentMessage message) {
        log.error("payment_recover_to_dlq transactionId={} error={}", message.transactionId(), ex.getMessage());
        paymentService.markFailed(message.transactionId(), ex.getMessage());
        rabbitTemplate.convertAndSend(deadLetterExchange, deadLetterRoutingKey, message);
    }
}
