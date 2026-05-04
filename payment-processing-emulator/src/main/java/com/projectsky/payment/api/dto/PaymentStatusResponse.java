package com.projectsky.payment.api.dto;

import com.projectsky.payment.domain.TransactionState;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentStatusResponse(
        UUID transactionId,
        String merchantId,
        BigDecimal amount,
        String currency,
        String description,
        TransactionState state,
        int retryCount,
        String failureReason,
        Instant createdAt,
        Instant updatedAt
) {
}
