package com.samirsahoo.fintech.payment.saga;

import com.samirsahoo.fintech.payment.domain.Reservation;
import com.samirsahoo.fintech.payment.domain.ReservationRepository;
import com.samirsahoo.fintech.payment.legacy.AccountSnapshot;
import com.samirsahoo.fintech.payment.legacy.LegacyAccountClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentSagaOrchestratorTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private PaymentSagaSteps sagaSteps;
    @Mock
    private LegacyAccountClient legacyAccountClient;

    private PaymentSagaOrchestrator orchestrator;

    @BeforeEach
    void setUp() {
        orchestrator = new PaymentSagaOrchestrator(reservationRepository, sagaSteps, legacyAccountClient);
    }

    @Test
    void returnsDuplicateWithoutTouchingTheLegacyAccountOrTheSaga() {
        Reservation existing = new Reservation("idem-1", "ACC-1001", 1_000L, "USD");
        existing.setStatus(com.samirsahoo.fintech.payment.domain.ReservationStatus.SETTLED);
        when(reservationRepository.findByIdempotencyKey("idem-1")).thenReturn(Optional.of(existing));

        PaymentResult result = orchestrator.initiate("idem-1", "ACC-1001", 1_000L, "USD");

        assertThat(result.status()).isEqualTo(PaymentStatus.DUPLICATE);
        verifyNoInteractions(legacyAccountClient, sagaSteps);
    }

    @Test
    void rejectsPaymentWhenBalanceIsInsufficient() {
        when(reservationRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(legacyAccountClient.fetchAccount("ACC-1002"))
                .thenReturn(new AccountSnapshot("ACC-1002", "Daniel Osei", 500L, true));

        assertThatThrownBy(() -> orchestrator.initiate("idem-2", "ACC-1002", 1_000L, "USD"))
                .isInstanceOf(InsufficientFundsException.class);

        verifyNoInteractions(sagaSteps);
    }

    @Test
    void settlesWhenFundsAreSufficient() {
        when(reservationRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(legacyAccountClient.fetchAccount("ACC-1001"))
                .thenReturn(new AccountSnapshot("ACC-1001", "Priya Raman", 500_000L, true));

        Reservation reservation = new Reservation("idem-3", "ACC-1001", 1_000L, "USD");
        when(sagaSteps.reserve("idem-3", "ACC-1001", 1_000L, "USD")).thenReturn(reservation);

        PaymentResult result = orchestrator.initiate("idem-3", "ACC-1001", 1_000L, "USD");

        assertThat(result.status()).isEqualTo(PaymentStatus.SETTLED);
        verify(sagaSteps).settle(reservation);
    }

    @Test
    void compensatesWhenSettlementFails() {
        when(reservationRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(legacyAccountClient.fetchAccount("ACC-1001"))
                .thenReturn(new AccountSnapshot("ACC-1001", "Priya Raman", 500_000L, true));

        Reservation reservation = new Reservation("idem-4", "ACC-1001",
                PaymentSagaSteps.POISON_PILL_AMOUNT_CENTS, "USD");
        when(sagaSteps.reserve(anyString(), anyString(), anyLong(), anyString())).thenReturn(reservation);
        org.mockito.Mockito.doThrow(new SettlementFailedException(reservation.getId()))
                .when(sagaSteps).settle(reservation);

        PaymentResult result = orchestrator.initiate("idem-4", "ACC-1001",
                PaymentSagaSteps.POISON_PILL_AMOUNT_CENTS, "USD");

        assertThat(result.status()).isEqualTo(PaymentStatus.FAILED);
        verify(sagaSteps).compensateRelease(reservation);
    }
}
