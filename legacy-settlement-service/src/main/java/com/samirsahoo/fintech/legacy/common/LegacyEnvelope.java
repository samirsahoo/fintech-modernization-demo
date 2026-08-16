package com.samirsahoo.fintech.legacy.common;

/**
 * Every legacy endpoint in this stand-in wraps its payload in this envelope,
 * the way a real 15-year-old core banking API tends to. New services are not
 * expected to understand this shape - see the anti-corruption layer in
 * payment-service's {@code legacy} package.
 */
public record LegacyEnvelope<T>(ResponseHeader responseHeader, T payload) {

    public record ResponseHeader(String statusCode, String systemId) {
    }

    public static <T> LegacyEnvelope<T> ok(T payload) {
        return new LegacyEnvelope<>(new ResponseHeader("OK", "LEGACY-CORE"), payload);
    }

    public static <T> LegacyEnvelope<T> error(String statusCode) {
        return new LegacyEnvelope<>(new ResponseHeader(statusCode, "LEGACY-CORE"), null);
    }
}
