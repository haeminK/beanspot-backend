package com.beanSpot.WEB3_4_Poten_BE.domain.payment.service;

import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.Reservation;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.entity.ReservationStatus;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.repository.ReservationRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.repository.TimeSlotRepository;
import com.beanSpot.WEB3_4_Poten_BE.domain.reservation.service.SoldOutCache;
import com.beanSpot.WEB3_4_Poten_BE.global.exceptions.ServiceException;
import com.beanSpot.WEB3_4_Poten_BE.global.util.timeProvider.TimeProvider;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;

@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentService {
    private final ReservationRepository reservations;
    private final TimeSlotRepository slots;
    private final TransactionTemplate transactions;
    private final SoldOutCache cache;
    private final TimeProvider clock;

    @Value("${STRIPE_SECRET_KEY:}")
    private String key;
    @Value("${STRIPE_SUCCESS_URL:}")
    private String successUrl;
    @Value("${STRIPE_CANCEL_URL:}")
    private String cancelUrl;
    @Value("${STRIPE_WEBHOOK_SECRET:}")
    private String webhookSecret;

    private JsonNode post(String path, String requestId, LinkedMultiValueMap<String, String> form) {
        if (key.isBlank()) throw new ServiceException(503, "The Stripe secret key is missing.");
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(8000);
        try {
            JsonNode result = RestClient.builder().requestFactory(factory).baseUrl("https://api.stripe.com/v1")
                    .build().post().uri(path).headers(headers -> headers.setBearerAuth(key))
                    .header("Idempotency-Key", requestId)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().body(JsonNode.class);
            if (result == null || result.path("id").asText().isBlank()) {
                throw new ServiceException(502, "Stripe returned an invalid response.");
            }
            return result;
        } catch (RestClientException ex) {
            throw new ServiceException(502, "The Stripe request failed.");
        }
    }

    public String checkout(Reservation reservation) {
        if (successUrl.isBlank() || cancelUrl.isBlank() || webhookSecret.isBlank()) {
            throw new ServiceException(503, "Stripe Checkout is not configured.");
        }
        var form = new LinkedMultiValueMap<String, String>();
        form.add("mode", "payment");
        form.add("payment_method_types[0]", "card");
        form.add("success_url", successUrl);
        form.add("cancel_url", cancelUrl);
        form.add("metadata[reservationId]", reservation.getId().toString());
        // Stripe requires at least 30 minutes for automatic expiration. Close earlier via /expire.
        form.add("expires_at", Long.toString(Instant.now().plusSeconds(31 * 60).getEpochSecond()));
        form.add("locale", "en");
        form.add("adaptive_pricing[enabled]", "false");
        form.add("line_items[0][price_data][currency]", "usd");
        form.add("line_items[0][price_data][unit_amount]", reservation.getAmountCents().toString());
        form.add("line_items[0][price_data][product_data][name]", "Cafe reservation fee");
        form.add("line_items[0][quantity]", "1");
        JsonNode session = post("/checkout/sessions", "booking-" + reservation.getId(), form);
        String url = session.path("url").asText("");
        if (url.isBlank()) throw new ServiceException(502, "Stripe did not return a checkout URL.");
        transactions.executeWithoutResult(tx -> {
            Reservation current = reservations.lockById(reservation.getId()).orElseThrow();
            if (current.getStatus() != ReservationStatus.HOLD) throw new ServiceException(409, "This reservation has been canceled.");
            current.attachCheckout(session.get("id").asText());
        });
        return url;
    }

    public void releaseHold(long id) {
        Long slot = transactions.execute(tx -> {
            Reservation reservation = reservations.lockById(id).orElseThrow();
            if (reservation.getStatus() != ReservationStatus.HOLD) return null;
            reservation.cancel();
            return reservation.getTimeSlot().getId();
        });
        if (slot != null) {
            cache.evict(slot);
            expireCheckout(id);
        }
    }

    public void expireCheckout(long id) {
        Reservation reservation = reservations.findById(id).orElseThrow();
        String sessionId = reservation.getStripeSessionId();
        if (sessionId == null || reservation.getPaymentIntentId() != null
                || reservation.getStatus() != ReservationStatus.CANCELLED) return;
        try {
            post("/checkout/sessions/" + sessionId + "/expire", "expire-" + sessionId,
                    new LinkedMultiValueMap<>());
        } catch (ServiceException ex) {
            // An already completed session cannot be expired. Late payments follow the refund path.
            log.warn("Could not expire Stripe Checkout for reservation {}", id);
        }
    }

    public void event(JsonNode event) {
        String type = event.path("type").asText();
        JsonNode session = event.path("data").path("object");
        long id = session.path("metadata").path("reservationId").asLong();
        boolean completed = type.equals("checkout.session.completed");
        if (id <= 0 || (!completed && !type.equals("checkout.session.expired"))) return;
        Long released = transactions.execute(tx -> {
            // Serialize confirmation with allocation across HOLD expiry. Always lock slot before reservation.
            Long slotId = completed ? slots.lockByReservationId(id).orElseThrow().getId() : null;
            Reservation reservation = reservations.lockById(id).orElseThrow();
            if (completed && !slotId.equals(reservation.getTimeSlot().getId())) {
                throw new ServiceException(409, "The reservation slot has changed.");
            }
            if (!session.path("id").asText().equals(reservation.getStripeSessionId())) {
                throw new ServiceException(409, "The checkout session does not match this reservation.");
            }
            if (!completed) {
                if (reservation.getStatus() != ReservationStatus.HOLD) return null;
                reservation.cancel();
                return reservation.getTimeSlot().getId();
            }
            if (reservation.getPaymentIntentId() != null) return null;
            String intent = session.path("payment_intent").asText("");
            if (!"paid".equals(session.path("payment_status").asText()) || intent.isBlank()
                    || !reservation.matchesPayment(session.path("currency").asText(),
                            session.path("amount_total").asLong(-1))) {
                throw new ServiceException(400, "Payment details do not match this reservation.");
            }
            reservation.paid(intent, clock.now());
            return reservation.isRefundPending() ? reservation.getTimeSlot().getId() : null;
        });
        if (released != null) cache.evict(released);
        refundIfPending(id);
    }

    @Scheduled(fixedDelay = 5000)
    public void expireHolds() {
        for (Reservation hold : reservations.findTop100ByStatusAndExpiresAtLessThanEqual(
                ReservationStatus.HOLD, clock.now())) {
            releaseHold(hold.getId());
        }
    }

    @Scheduled(fixedDelay = 60000)
    public void retryRefunds() {
        for (Reservation reservation : reservations.findTop50ByRefundPendingTrueOrderByUpdatedAtAsc()) {
            refundIfPending(reservation.getId());
        }
    }

    public void refundIfPending(long id) {
        Reservation reservation = reservations.findById(id).orElseThrow();
        if (!reservation.isRefundPending()) return;
        var form = new LinkedMultiValueMap<String, String>();
        form.add("payment_intent", reservation.getPaymentIntentId());
        try {
            JsonNode refund = post("/refunds", "refund-" + reservation.getPaymentIntentId(), form);
            if (!"succeeded".equals(refund.path("status").asText()) && !"pending".equals(refund.path("status").asText())) {
                log.error("Stripe refund failed reservation={}", id);
                return;
            }
            transactions.executeWithoutResult(tx -> reservations.lockById(id).orElseThrow().refunded());
        } catch (ServiceException ex) {
            log.warn("Stripe refund will be retried reservation={}", id);
        }
    }
}
