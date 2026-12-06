package com.cgv.paymentservice.service;

import com.cgv.paymentservice.dto.ReconcileResponse;
import com.cgv.paymentservice.entity.Payment;
import com.cgv.paymentservice.enums.PaymentStatus;
import com.cgv.paymentservice.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StalePaymentReconcileJobTest {

    private PaymentRepository repository;
    private PaymentAdminService adminService;
    private MutableClock clock;
    private StalePaymentReconcileJob job;
    private List<Payment> pending;

    @BeforeEach
    void setUp() {
        repository = mock(PaymentRepository.class);
        adminService = mock(PaymentAdminService.class);
        clock = new MutableClock(Instant.parse("2026-12-06T08:00:00Z"));
        job = new StalePaymentReconcileJob(repository, adminService, clock);
        pending = new ArrayList<>();
        when(repository.findTop100ByProviderAndStatusAndCreatedAtBeforeOrderByCreatedAtAsc(eq("VNPAY"), eq(PaymentStatus.PENDING), any()))
                .thenAnswer(invocation -> List.copyOf(pending));
    }

    @Test
    void stillPendingPaymentIsAskedAgainLessAndLessOften() {
        Payment payment = payment();
        pending.add(payment);
        when(adminService.reconcile(payment.getId(), null)).thenReturn(result(payment, PaymentStatus.PENDING));

        job.reconcileStalePayments();
        verify(adminService, times(1)).reconcile(payment.getId(), null);

        clock.advance(Duration.ofMinutes(4));
        job.reconcileStalePayments();
        verify(adminService, times(1)).reconcile(payment.getId(), null);

        clock.advance(Duration.ofMinutes(1));
        job.reconcileStalePayments();
        verify(adminService, times(2)).reconcile(payment.getId(), null);

        // Lần 2 vẫn PENDING: chờ 10 phút
        clock.advance(Duration.ofMinutes(9));
        job.reconcileStalePayments();
        verify(adminService, times(2)).reconcile(payment.getId(), null);
        clock.advance(Duration.ofMinutes(1));
        job.reconcileStalePayments();
        verify(adminService, times(3)).reconcile(payment.getId(), null);
        assertEquals(3, job.attemptsView().get(payment.getId()).count());
    }

    @Test
    void resolvedPaymentLeavesTheRetrySchedule() {
        Payment payment = payment();
        pending.add(payment);
        when(adminService.reconcile(payment.getId(), null)).thenReturn(result(payment, PaymentStatus.FAILED));

        job.reconcileStalePayments();

        assertTrue(job.attemptsView().isEmpty());
    }

    @Test
    void gatewayErrorAlsoBacksOff() {
        Payment payment = payment();
        pending.add(payment);
        when(adminService.reconcile(payment.getId(), null)).thenThrow(new RuntimeException("timeout"));

        job.reconcileStalePayments();
        clock.advance(Duration.ofMinutes(2));
        job.reconcileStalePayments();

        verify(adminService, times(1)).reconcile(payment.getId(), null);
        assertEquals(1, job.attemptsView().get(payment.getId()).count());
    }

    @Test
    void paymentSettledElsewhereIsDroppedFromSchedule() {
        Payment payment = payment();
        pending.add(payment);
        when(adminService.reconcile(payment.getId(), null)).thenReturn(result(payment, PaymentStatus.PENDING));
        job.reconcileStalePayments();
        assertEquals(1, job.attemptsView().size());

        pending.clear(); // callback/admin đã chuyển giao dịch khỏi PENDING
        job.reconcileStalePayments();

        assertTrue(job.attemptsView().isEmpty());
    }

    @Test
    void waitingPaymentsDoNotStarveNewerOnes() {
        IntStream.range(0, 25).forEach(i -> pending.add(payment()));
        when(adminService.reconcile(any(), isNull())).thenAnswer(invocation -> {
            UUID id = invocation.getArgument(0);
            Payment payment = pending.stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();
            return result(payment, PaymentStatus.PENDING);
        });

        job.reconcileStalePayments();
        verify(adminService, times(StalePaymentReconcileJob.BATCH_SIZE)).reconcile(any(), isNull());

        clock.advance(Duration.ofMinutes(1));
        job.reconcileStalePayments();
        verify(adminService, times(25)).reconcile(any(), isNull());
        for (Payment payment : pending) {
            verify(adminService, times(1)).reconcile(payment.getId(), null);
        }
    }

    @Test
    void backoffDoublesUpToTheCap() {
        assertEquals(Duration.ofMinutes(5), StalePaymentReconcileJob.backoff(1));
        assertEquals(Duration.ofMinutes(10), StalePaymentReconcileJob.backoff(2));
        assertEquals(Duration.ofMinutes(320), StalePaymentReconcileJob.backoff(7));
        assertEquals(StalePaymentReconcileJob.MAX_BACKOFF, StalePaymentReconcileJob.backoff(8));
        assertEquals(StalePaymentReconcileJob.MAX_BACKOFF, StalePaymentReconcileJob.backoff(1_000));
    }

    private Payment payment() {
        Payment payment = new Payment();
        payment.setId(UUID.randomUUID());
        payment.setTransactionId("CGV_" + payment.getId());
        payment.setProvider("VNPAY");
        payment.setStatus(PaymentStatus.PENDING);
        return payment;
    }

    private static ReconcileResponse result(Payment payment, PaymentStatus status) {
        return ReconcileResponse.builder()
                .paymentId(payment.getId())
                .transactionId(payment.getTransactionId())
                .localStatus(status)
                .gatewayResponseCode("99")
                .matched(true)
                .message("VNPay không tìm thấy giao dịch thành công (mã 99: Unexpected error)")
                .build();
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
