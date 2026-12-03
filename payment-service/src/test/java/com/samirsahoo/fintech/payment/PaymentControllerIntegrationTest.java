package com.samirsahoo.fintech.payment;

import com.samirsahoo.fintech.payment.legacy.AccountSnapshot;
import com.samirsahoo.fintech.payment.legacy.LegacyAccountClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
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
    void reusingAnIdempotencyKeyForADifferentPaymentIsRejected() throws Exception {
        givenAccount("ACC-REUSE", 500_000L);

        pay("reuse-key", "ACC-REUSE", 5_000L).andExpect(status().isCreated());

        pay("reuse-key", "ACC-REUSE", 6_000L)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void earlierPaymentsReduceTheAvailableFunds() throws Exception {
        givenAccount("ACC-SPEND", 120_000L);

        pay("spend-1", "ACC-SPEND", 100_000L).andExpect(status().isCreated());

        pay("spend-2", "ACC-SPEND", 50_000L)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"));
        pay("spend-3", "ACC-SPEND", 20_000L).andExpect(status().isCreated());
    }

    @Test
    void releasedReservationsDoNotReduceTheAvailableFunds() throws Exception {
        givenAccount("ACC-RELEASE", 100_000L);

        pay("release-1", "ACC-RELEASE", 99_999L).andExpect(jsonPath("$.status").value("FAILED"));

        pay("release-2", "ACC-RELEASE", 100_000L).andExpect(status().isCreated());
    }

    @Test
    void concurrentPaymentsCannotOverspendAnAccount() throws Exception {
        givenAccount("ACC-RACE", 10_000L);
        int attempts = 8;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < attempts; i++) {
                String key = "race-" + i;
                results.add(pool.submit(() -> {
                    start.await();
                    return pay(key, "ACC-RACE", 10_000L).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();

            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsOnlyOnce(201).containsOnly(201, 422);
        } finally {
            pool.shutdownNow();
        }
    }

    private void givenAccount(String accountId, long balanceCents) {
        when(legacyAccountClient.fetchAccount(accountId))
                .thenReturn(new AccountSnapshot(accountId, "Test Holder", balanceCents, true));
    }

    private ResultActions pay(String key, String accountId, long amountCents) throws Exception {
        return mockMvc.perform(post("/payments")
                .header("Idempotency-Key", key)
                .contentType("application/json")
                .content("""
                        {"accountId":"%s","amountCents":%d,"currency":"USD"}""".formatted(accountId, amountCents)));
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
