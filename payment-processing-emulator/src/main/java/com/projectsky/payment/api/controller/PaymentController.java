package com.projectsky.payment.api.controller;

import com.projectsky.payment.api.dto.CreatePaymentRequest;
import com.projectsky.payment.api.dto.CreatePaymentResponse;
import com.projectsky.payment.api.dto.PaymentStatusResponse;
import com.projectsky.payment.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CreatePaymentResponse createPayment(@Valid @RequestBody CreatePaymentRequest request) {
        return paymentService.createPayment(request);
    }

    @GetMapping("/{transactionId}")
    public PaymentStatusResponse getPaymentStatus(@PathVariable UUID transactionId) {
        return paymentService.getStatus(transactionId);
    }
}
