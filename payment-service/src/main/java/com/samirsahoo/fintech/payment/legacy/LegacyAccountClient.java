package com.samirsahoo.fintech.payment.legacy;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * The only door into the legacy account API. Everything downstream of this
 * class deals exclusively in {@link AccountSnapshot} - the translation from
 * legacy's wire shape happens right here, and nowhere else, via
 * {@link LegacyAccountAdapter}.
 * <p>
 * Wrapped in a circuit breaker: after enough consecutive failures calling out
 * to the legacy estate, the breaker opens and short-circuits straight to the
 * fallback instead of piling up threads waiting on a system that's already
 * struggling.
 */
@Component
public class LegacyAccountClient {

    private static final Logger log = LoggerFactory.getLogger(LegacyAccountClient.class);

    private final RestClient legacyServiceClient;

    public LegacyAccountClient(@Qualifier("legacyServiceClient") RestClient legacyServiceClient) {
        this.legacyServiceClient = legacyServiceClient;
    }

    @CircuitBreaker(name = "legacyAccount", fallbackMethod = "fetchAccountFallback")
    public AccountSnapshot fetchAccount(String accountId) {
        LegacyEnvelope<LegacyAccountRecord> envelope = legacyServiceClient.get()
                .uri("/accounts/{id}", accountId)
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<LegacyEnvelope<LegacyAccountRecord>>() {
                });

        if (envelope == null || envelope.payload() == null) {
            throw new AccountUnavailableException(accountId, null);
        }
        return LegacyAccountAdapter.toSnapshot(envelope.payload());
    }

    @SuppressWarnings("unused")
    private AccountSnapshot fetchAccountFallback(String accountId, Throwable throwable) {
        log.warn("Circuit breaker fallback for account {}: {}", accountId, throwable.toString());
        throw new AccountUnavailableException(accountId, throwable);
    }
}
