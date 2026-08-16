package com.samirsahoo.fintech.notification;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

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
                .andExpect(jsonPath("$[0].reservationId").value("res-1"));
    }
}
