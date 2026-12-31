package com.beanSpot.WEB3_4_Poten_BE.domain.payment.controller;

import com.beanSpot.WEB3_4_Poten_BE.domain.payment.service.PaymentService;
import com.beanSpot.WEB3_4_Poten_BE.global.exceptions.ServiceException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

import static java.nio.charset.StandardCharsets.UTF_8;

@RestController
@RequiredArgsConstructor
public class StripeWebhookController {
    private final PaymentService payments;
    private final ObjectMapper mapper;

    @Value("${STRIPE_WEBHOOK_SECRET:}")
    private String secret;

    @PostMapping("/payments/stripe/webhook")
    public void webhook(@RequestHeader(value = "Stripe-Signature", defaultValue = "") String header,
                        @RequestBody byte[] payload) throws GeneralSecurityException, IOException {
        if (secret.isBlank()) throw new ServiceException(503, "The Stripe webhook secret is missing.");
        String[] fields = header.split(",");
        long timestamp = 0;
        for (String field : fields) {
            if (field.matches("t=[0-9]{1,11}")) timestamp = Long.parseLong(field.substring(2));
        }
        if (Math.abs(Instant.now().getEpochSecond() - timestamp) <= 300) {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(UTF_8), "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(UTF_8));
            byte[] expected = mac.doFinal(payload);
            for (String field : fields) {
                if (field.matches("v1=[a-fA-F0-9]{64}") &&
                        MessageDigest.isEqual(expected, HexFormat.of().parseHex(field.substring(3)))) {
                    payments.event(mapper.readTree(payload));
                    return;
                }
            }
        }
        throw new ServiceException(400, "Invalid Stripe signature.");
    }
}
