package com.projectsky.payment.api.dto;

import com.projectsky.payment.domain.TransactionState;

import java.util.UUID;

public record CreatePaymentResponse(
        UUID transactionId,
        TransactionState state
) {
}
