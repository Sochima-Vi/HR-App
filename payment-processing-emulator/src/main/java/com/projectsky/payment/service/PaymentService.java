package com.projectsky.payment.service;

import com.projectsky.payment.api.dto.CreatePaymentRequest;
import com.projectsky.payment.api.dto.CreatePaymentResponse;
import com.projectsky.payment.api.dto.PaymentStatusResponse;
import com.projectsky.payment.domain.PaymentTransaction;
import com.projectsky.payment.domain.TransactionState;
import com.projectsky.payment.messaging.PaymentMessage;
import com.projectsky.payment.repository.PaymentTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentTransactionRepository repository;
    private final RabbitTemplate rabbitTemplate;

    @Value("${app.messaging.exchange}")
    private String exchange;

    @Value("${app.messaging.routing-key}")
    private String routingKey;

    @Transactional
    public CreatePaymentResponse createPayment(CreatePaymentRequest request) {
        PaymentTransaction tx = PaymentTransaction.builder()
                .merchantId(request.merchantId())
                .amount(request.amount())
                .currency(request.currency().toUpperCase())
                .description(request.description())
                .state(TransactionState.PENDING)
                .retryCount(0)
                .build();

        tx = repository.save(tx);

        // Send after commit so the consumer always finds the row in the DB.
        final UUID txId = tx.getId();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                rabbitTemplate.convertAndSend(exchange, routingKey, new PaymentMessage(txId));
            }
        });

        log.info("payment_created transactionId={} merchantId={} amount={} currency={} state={}",
                tx.getId(), tx.getMerchantId(), tx.getAmount(), tx.getCurrency(), tx.getState());

        return new CreatePaymentResponse(tx.getId(), tx.getState());
    }

    @Transactional(readOnly = true)
    public PaymentStatusResponse getStatus(UUID transactionId) {
        PaymentTransaction tx = repository.findById(transactionId)
                .orElseThrow(() -> new RuntimeException("Transaction not found: " + transactionId));

        return new PaymentStatusResponse(
                tx.getId(),
                tx.getMerchantId(),
                tx.getAmount(),
                tx.getCurrency(),
                tx.getDescription(),
                tx.getState(),
                tx.getRetryCount(),
                tx.getFailureReason(),
                tx.getCreatedAt(),
                tx.getUpdatedAt()
        );
    }

    @Transactional
    public void markSuccess(UUID transactionId) {
        PaymentTransaction tx = repository.findById(transactionId)
                .orElseThrow(() -> new RuntimeException("Transaction not found: " + transactionId));
        tx.setState(TransactionState.SUCCESS);
        tx.setFailureReason(null);
        repository.save(tx);
        log.info("payment_success transactionId={}", transactionId);
    }

    @Transactional
    public void markFailed(UUID transactionId, String reason) {
        PaymentTransaction tx = repository.findById(transactionId)
                .orElseThrow(() -> new RuntimeException("Transaction not found: " + transactionId));
        tx.setState(TransactionState.FAILED);
        tx.setFailureReason(reason);
        repository.save(tx);
        log.warn("payment_failed transactionId={} reason={}", transactionId, reason);
    }

    @Transactional
    public void incrementRetry(UUID transactionId) {
        PaymentTransaction tx = repository.findById(transactionId)
                .orElseThrow(() -> new RuntimeException("Transaction not found: " + transactionId));
        tx.setRetryCount(tx.getRetryCount() + 1);
        repository.save(tx);
        log.info("payment_retry transactionId={} retryCount={}", transactionId, tx.getRetryCount());
    }
}
