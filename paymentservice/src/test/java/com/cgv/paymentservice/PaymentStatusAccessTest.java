package com.cgv.paymentservice;

import com.cgv.commondto.exception.BusinessException;
import com.cgv.paymentservice.config.VnpayConfig;
import com.cgv.paymentservice.entity.Payment;
import com.cgv.paymentservice.enums.PaymentStatus;
import com.cgv.paymentservice.repository.PaymentRepository;
import com.cgv.paymentservice.service.impl.VnpayPayment;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** GET /payments/booking/{id}: chỉ chủ đơn hoặc nhân sự có quyền mới xem được giao dịch. */
class PaymentStatusAccessTest {
    @Test void onlyOwnerOrPrivilegedCanSeePaymentStatus() {
        PaymentRepository repo = mock(PaymentRepository.class);
        UUID bookingId = UUID.randomUUID();
        when(repo.findFirstByBookingIdOrderByCreatedAtDesc(bookingId)).thenReturn(Optional.of(Payment.builder()
                .id(UUID.randomUUID()).bookingId(bookingId).userId("owner").provider("VNPAY")
                .amount(new BigDecimal("110000")).status(PaymentStatus.SUCCESS).build()));
        VnpayPayment service = new VnpayPayment(new VnpayConfig(), null, repo, null, null, null);

        assertEquals(PaymentStatus.SUCCESS, service.getPaymentStatusByBookingId(bookingId, "owner", false).getStatus());
        assertEquals(PaymentStatus.SUCCESS, service.getPaymentStatusByBookingId(bookingId, "staff", true).getStatus());
        assertThrows(BusinessException.class, () -> service.getPaymentStatusByBookingId(bookingId, "someone-else", false));
        assertThrows(BusinessException.class, () -> service.getPaymentStatusByBookingId(bookingId, null, false));
    }
}
