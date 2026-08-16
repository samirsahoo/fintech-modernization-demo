package com.samirsahoo.fintech.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * This is the entire strangler-fig migration plan, expressed as routing rules:
 * capability that has moved to a new service gets its own route; everything
 * else falls through to the legacy monolith unchanged. As more capability
 * migrates, more specific routes get added above the catch-all, and the
 * catch-all's traffic share shrinks - the legacy route is never edited, only
 * pointed at less and less.
 */
@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator routes(RouteLocatorBuilder builder,
                                @Value("${routes.legacy-uri}") String legacyUri,
                                @Value("${routes.payment-uri}") String paymentUri) {
        return builder.routes()
                // Migrated capability: payment initiation now lives in payment-service,
                // which itself calls back into the legacy account API through an
                // anti-corruption layer rather than exposing it directly.
                .route("payments-migrated", r -> r.path("/payments/**")
                        .filters(f -> f.addResponseHeader("X-Strangler-Route", "migrated"))
                        .uri(paymentUri))
                // Unmigrated capability: routed straight through, byte for byte,
                // to the legacy monolith. No translation happens at this layer.
                .route("legacy-catch-all", r -> r.path("/**")
                        .filters(f -> f.addResponseHeader("X-Strangler-Route", "legacy"))
                        .uri(legacyUri))
                .build();
    }
}
