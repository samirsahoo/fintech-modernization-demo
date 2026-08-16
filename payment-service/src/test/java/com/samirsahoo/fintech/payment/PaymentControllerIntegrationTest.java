package com.samirsahoo.fintech.payment;

import com.samirsahoo.fintech.payment.legacy.AccountSnapshot;
import com.samirsahoo.fintech.payment.legacy.LegacyAccountClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LegacyAccountClient legacyAccountClient;

    @Test
    void sameIdempotencyKeyIsNotSettledTwice() throws Exception {
        when(legacyAccountClient.fetchAccount("ACC-1001"))
                .thenReturn(new AccountSnapshot("ACC-1001", "Priya Raman", 500_000L, true));

        String body = """
                {"accountId":"ACC-1001","amountCents":5000,"currency":"USD"}""";

        mockMvc.perform(post("/payments")
                        .header("Idempotency-Key", "test-key-1")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SETTLED"));

        mockMvc.perform(post("/payments")
                        .header("Idempotency-Key", "test-key-1")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DUPLICATE"));
    }

    @Test
    void missingIdempotencyKeyIsRejected() throws Exception {
        String body = """
                {"accountId":"ACC-1001","amountCents":5000,"currency":"USD"}""";

        mockMvc.perform(post("/payments")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isBadRequest());
    }
}
