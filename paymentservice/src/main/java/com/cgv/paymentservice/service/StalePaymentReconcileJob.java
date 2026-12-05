package com.cgv.paymentservice.service;

import com.cgv.paymentservice.entity.Payment;
import com.cgv.paymentservice.enums.PaymentStatus;
import com.cgv.paymentservice.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Tự đối soát (QUERYDR) các giao dịch VNPay còn PENDING sau khi đơn quá hạn thanh toán.
 * Môi trường không nhận được IPN (VD chạy local) hoặc khách đóng trang VNPay giữa chừng sẽ không có callback;
 * nếu VNPay xác nhận chưa thanh toán, giao dịch chuyển FAILED và BookingService nhả ghế ở lượt quét kế tiếp.
 * Giao dịch VNPay báo đã thanh toán vẫn giữ PENDING và được ghi log lệch để admin xử lý.
 */
@Component
@Slf4j(topic = "PAYMENT-RECONCILE-JOB")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "payment.reconcile.auto-enabled", havingValue = "true", matchIfMissing = true)
public class StalePaymentReconcileJob {

    /** Hạn thanh toán đơn là 10 phút từ lúc tạo; chỉ xét giao dịch đã tạo lâu hơn mức này. */
    static final Duration MIN_AGE = Duration.ofMinutes(12);

    private final PaymentRepository paymentRepository;
    private final PaymentAdminService paymentAdminService;

    @Scheduled(initialDelayString = "${payment.reconcile.initial-delay-ms:60000}",
            fixedDelayString = "${payment.reconcile.fixed-delay-ms:300000}")
    public void reconcileStalePayments() {
        List<Payment> candidates = paymentRepository.findTop20ByProviderAndStatusAndCreatedAtBeforeOrderByCreatedAtAsc(
                "VNPAY", PaymentStatus.PENDING, Instant.now().minus(MIN_AGE));
        for (Payment payment : candidates) {
            try {
                var result = paymentAdminService.reconcile(payment.getId(), null);
                log.info("Tự đối soát {}: {} ({})", payment.getTransactionId(), result.getLocalStatus(), result.getMessage());
            } catch (Exception exception) {
                log.warn("Tự đối soát {} thất bại: {}", payment.getTransactionId(), exception.getMessage());
            }
        }
    }
}
