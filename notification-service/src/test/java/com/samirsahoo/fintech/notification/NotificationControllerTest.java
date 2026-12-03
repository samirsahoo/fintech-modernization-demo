package com.samirsahoo.fintech.notification;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void recordsAndListsAReceivedLedgerEvent() throws Exception {
        String body = """
                {"reservationId":"res-1","accountId":"ACC-1001","amountCents":5000,
                 "currency":"USD","settledAt":"2026-01-01T00:00:00Z"}""";

        mockMvc.perform(post("/events/ledger")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isAccepted());

        mockMvc.perform(get("/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.reservationId == 'res-1')]", hasSize(1)));
    }

    @Test
    void redeliveredEventIsAcceptedButRecordedOnce() throws Exception {
        String body = """
                {"reservationId":"res-dup","accountId":"ACC-1001","amountCents":5000,
                 "currency":"USD","settledAt":"2026-01-01T00:00:00Z"}""";

        for (int delivery = 0; delivery < 2; delivery++) {
            mockMvc.perform(post("/events/ledger")
                            .contentType("application/json")
                            .content(body))
                    .andExpect(status().isAccepted());
        }

        mockMvc.perform(get("/notifications"))
                .andExpect(jsonPath("$[?(@.reservationId == 'res-dup')]", hasSize(1)));
    }
}
