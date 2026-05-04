package com.projectsky.payment.messaging;

import java.io.Serializable;
import java.util.UUID;

public record PaymentMessage(UUID transactionId) implements Serializable {
}
