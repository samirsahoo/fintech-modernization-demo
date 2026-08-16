package com.samirsahoo.fintech.payment.legacy;

/** Matches legacy-settlement-service's response envelope, field for field. */
record LegacyEnvelope<T>(ResponseHeader responseHeader, T payload) {

    record ResponseHeader(String statusCode, String systemId) {
    }
}
