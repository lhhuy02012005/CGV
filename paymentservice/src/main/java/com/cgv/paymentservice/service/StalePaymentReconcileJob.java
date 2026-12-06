package com.cgv.paymentservice.service;

import com.cgv.paymentservice.dto.ReconcileResponse;
import com.cgv.paymentservice.entity.Payment;
import com.cgv.paymentservice.enums.PaymentStatus;
import com.cgv.paymentservice.repository.PaymentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Tự đối soát (QUERYDR) các giao dịch VNPay còn PENDING sau khi đơn quá hạn thanh toán.
 * Môi trường không nhận được IPN (VD chạy local) hoặc khách đóng trang VNPay giữa chừng sẽ không có callback;
 * nếu VNPay xác nhận chưa thanh toán, giao dịch chuyển FAILED và BookingService nhả ghế ở lượt quét kế tiếp.
 * Giao dịch VNPay báo đã thanh toán vẫn giữ PENDING và được ghi log lệch để admin xử lý.
 *
 * Giao dịch đối soát xong mà vẫn PENDING (VNPay chưa trả lời được, VD sandbox luôn trả mã 99) được hỏi lại
 * thưa dần: 5 phút, 10, 20... tối đa {@link #MAX_BACKOFF}, để không gọi VNPay và ghi log giao dịch mỗi 5 phút mãi mãi.
 * Lịch thử lại giữ trong bộ nhớ: khởi động lại service thì mỗi giao dịch được hỏi lại một lần rồi giãn tiếp.
 */
@Component
@Slf4j(topic = "PAYMENT-RECONCILE-JOB")
@ConditionalOnProperty(name = "payment.reconcile.auto-enabled", havingValue = "true", matchIfMissing = true)
public class StalePaymentReconcileJob {

    /** Hạn thanh toán đơn là 10 phút từ lúc tạo; chỉ xét giao dịch đã tạo lâu hơn mức này. */
    static final Duration MIN_AGE = Duration.ofMinutes(12);
    /** Mỗi lượt hỏi VNPay tối đa chừng này giao dịch. */
    static final int BATCH_SIZE = 20;
    static final Duration BASE_BACKOFF = Duration.ofMinutes(5);
    static final Duration MAX_BACKOFF = Duration.ofHours(6);

    private final PaymentRepository paymentRepository;
    private final PaymentAdminService paymentAdminService;
    private final Clock clock;
    /** paymentId -> số lần đã hỏi mà vẫn PENDING và thời điểm được hỏi lại. */
    private final Map<UUID, Attempt> attempts = new ConcurrentHashMap<>();

    record Attempt(int count, Instant nextAt) {
    }

    @Autowired
    public StalePaymentReconcileJob(PaymentRepository paymentRepository, PaymentAdminService paymentAdminService) {
        this(paymentRepository, paymentAdminService, Clock.systemUTC());
    }

    StalePaymentReconcileJob(PaymentRepository paymentRepository, PaymentAdminService paymentAdminService, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.paymentAdminService = paymentAdminService;
        this.clock = clock;
    }

    @Scheduled(initialDelayString = "${payment.reconcile.initial-delay-ms:60000}",
            fixedDelayString = "${payment.reconcile.fixed-delay-ms:300000}")
    public void reconcileStalePayments() {
        Instant now = clock.instant();
        // Lấy rộng hơn BATCH_SIZE: giao dịch cũ đang chờ hỏi lại không được chặn giao dịch mới hơn
        List<Payment> candidates = paymentRepository.findTop100ByProviderAndStatusAndCreatedAtBeforeOrderByCreatedAtAsc(
                "VNPAY", PaymentStatus.PENDING, now.minus(MIN_AGE));
        Set<UUID> candidateIds = candidates.stream().map(Payment::getId).collect(Collectors.toSet());
        // Giao dịch đã rời PENDING (callback, admin xử lý) thì bỏ khỏi lịch
        attempts.keySet().retainAll(candidateIds);

        List<Payment> due = candidates.stream()
                .filter(payment -> isDue(payment.getId(), now))
                .limit(BATCH_SIZE)
                .toList();
        for (Payment payment : due) {
            reconcileOne(payment, now);
        }
    }

    private boolean isDue(UUID paymentId, Instant now) {
        Attempt attempt = attempts.get(paymentId);
        return attempt == null || !now.isBefore(attempt.nextAt());
    }

    private void reconcileOne(Payment payment, Instant now) {
        try {
            ReconcileResponse result = paymentAdminService.reconcile(payment.getId(), null);
            if (result.getLocalStatus() != PaymentStatus.PENDING) {
                attempts.remove(payment.getId());
                log.info("Tự đối soát {}: {} ({})", payment.getTransactionId(), result.getLocalStatus(), result.getMessage());
                return;
            }
            Attempt next = scheduleRetry(payment.getId(), now);
            // Lần đầu ghi INFO; các lần sau chỉ DEBUG vì nội dung giống hệt, lý do đã nằm trong log giao dịch
            if (next.count() == 1) {
                log.info("Tự đối soát {}: vẫn PENDING ({}), hỏi lại lúc {}",
                        payment.getTransactionId(), result.getMessage(), next.nextAt());
            } else {
                log.debug("Tự đối soát {} lần {}: vẫn PENDING ({}), hỏi lại lúc {}",
                        payment.getTransactionId(), next.count(), result.getMessage(), next.nextAt());
            }
        } catch (Exception exception) {
            Attempt next = scheduleRetry(payment.getId(), now);
            log.warn("Tự đối soát {} thất bại lần {}: {}; hỏi lại lúc {}",
                    payment.getTransactionId(), next.count(), exception.getMessage(), next.nextAt());
        }
    }

    private Attempt scheduleRetry(UUID paymentId, Instant now) {
        return attempts.compute(paymentId, (id, previous) -> {
            int count = previous == null ? 1 : previous.count() + 1;
            return new Attempt(count, now.plus(backoff(count)));
        });
    }

    /** 5 phút sau lần 1, gấp đôi mỗi lần, tối đa MAX_BACKOFF. */
    static Duration backoff(int failedAttempts) {
        int doublings = Math.min(Math.max(failedAttempts - 1, 0), 10);
        Duration delay = BASE_BACKOFF.multipliedBy(1L << doublings);
        return delay.compareTo(MAX_BACKOFF) > 0 ? MAX_BACKOFF : delay;
    }

    /** Cho test: lịch hỏi lại hiện tại. */
    Map<UUID, Attempt> attemptsView() {
        return Map.copyOf(attempts);
    }
}
