package com.cgv.paymentservice.service;

import com.cgv.commondto.exception.BusinessException;
import com.cgv.paymentservice.dto.PaymentAdminResponse;
import com.cgv.paymentservice.dto.ReconcileResponse;
import com.cgv.paymentservice.entity.Payment;
import com.cgv.paymentservice.enums.PaymentStatus;
import com.cgv.paymentservice.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PaymentAdminServiceTest {
    PaymentRepository repository;
    VnpayMerchantClient client;
    BookingPaymentAccess bookingAccess;
    PaymentAdminService service;
    UUID bookingId;
    Payment payment;

    @BeforeEach
    void setUp() {
        repository = mock(PaymentRepository.class);
        client = mock(VnpayMerchantClient.class);
        bookingAccess = mock(BookingPaymentAccess.class);
        service = new PaymentAdminService(repository, client, bookingAccess);
        bookingId = UUID.randomUUID();
        payment = Payment.builder()
                .id(UUID.randomUUID())
                .bookingId(bookingId)
                .userId("member")
                .provider("VNPAY")
                .amount(new BigDecimal("110000"))
                .status(PaymentStatus.SUCCESS)
                .transactionId("CGV_" + bookingId + "_1795000000000")
                .raw("VNPAY_TRANS_NO:14123456")
                .build();
        when(repository.findFirstByBookingIdOrderByCreatedAtDesc(bookingId)).thenReturn(Optional.of(payment));
        when(repository.findByIdForUpdate(payment.getId())).thenReturn(Optional.of(payment));
        when(repository.findById(payment.getId())).thenReturn(Optional.of(payment));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(repository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(bookingAccess.bookingStatus(bookingId)).thenReturn("CONFIRMED");
    }

    static VnpayMerchantClient.GatewayResult gateway(Map<String, String> fields, boolean signatureValid) {
        return new VnpayMerchantClient.GatewayResult(fields, "{}", "{}", signatureValid);
    }

    @Test void refundSuccessMarksPaymentRefunded() {
        when(client.refund(eq(payment), eq("admin1"), any()))
                .thenReturn(gateway(Map.of("vnp_ResponseCode", "00", "vnp_TransactionNo", "999"), true));

        PaymentAdminResponse result = service.refundByBooking(bookingId, "admin1", "127.0.0.1");

        assertEquals(PaymentStatus.REFUNDED, result.getStatus());
        assertEquals(0, new BigDecimal("110000").compareTo(payment.getRefundAmount()));
        assertNotNull(payment.getRefundedAt());
        assertEquals(1, payment.getPaymentLogs().size());
    }

    @Test void refundRejectedByVnpayKeepsSuccessAndLogsFailure() {
        when(client.refund(any(), any(), any()))
                .thenReturn(gateway(Map.of("vnp_ResponseCode", "94", "vnp_Message", "Duplicate"), true));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.refundByBooking(bookingId, "admin1", "127.0.0.1"));

        assertTrue(ex.getMessage().contains("94"));
        assertEquals(PaymentStatus.SUCCESS, payment.getStatus());
        assertEquals(1, payment.getPaymentLogs().size());
    }

    @Test void unverifiableRefundResponseLocksPaymentAsRefundPending() {
        when(client.refund(any(), any(), any()))
                .thenReturn(gateway(Map.of("vnp_ResponseCode", "00"), false));

        assertThrows(BusinessException.class, () -> service.refundByBooking(bookingId, "admin1", "127.0.0.1"));
        assertEquals(PaymentStatus.REFUND_PENDING, payment.getStatus());
    }

    @Test void alreadyRefundedIsIdempotentAndDoesNotCallVnpay() {
        payment.setStatus(PaymentStatus.REFUNDED);
        assertEquals(PaymentStatus.REFUNDED, service.refundByBooking(bookingId, "admin1", null).getStatus());
        verifyNoInteractions(client);
    }

    @Test void checkedInTicketCannotBeRefunded() {
        when(bookingAccess.bookingStatus(bookingId)).thenReturn("USED");
        assertThrows(BusinessException.class, () -> service.refundByBooking(bookingId, "admin1", null));
        verifyNoInteractions(client);
    }

    @Test void bookingWithoutOnlinePaymentReturnsNull() {
        UUID freeBooking = UUID.randomUUID();
        when(repository.findFirstByBookingIdOrderByCreatedAtDesc(freeBooking)).thenReturn(Optional.empty());
        assertNull(service.refundByBooking(freeBooking, "admin1", null));
        verifyNoInteractions(client);
    }

    @Test void reconcileDetectsPendingPaymentThatVnpayMarkedPaid() {
        payment.setStatus(PaymentStatus.PENDING);
        when(client.queryTransaction(eq(payment), any())).thenReturn(gateway(Map.of(
                "vnp_ResponseCode", "00", "vnp_TransactionStatus", "00", "vnp_Amount", "11000000"), true));

        ReconcileResponse result = service.reconcile(payment.getId(), "127.0.0.1");

        assertFalse(result.isMatched());
        assertEquals(0, new BigDecimal("110000").compareTo(result.getGatewayAmount()));
        assertEquals(1, payment.getPaymentLogs().size());
    }

    @Test void reconcileMatchesSuccessfulPayment() {
        when(client.queryTransaction(any(), any())).thenReturn(gateway(Map.of(
                "vnp_ResponseCode", "00", "vnp_TransactionStatus", "00", "vnp_Amount", "11000000"), true));
        assertTrue(service.reconcile(payment.getId(), null).isMatched());
    }

    @Test void reconcileDetectsAmountMismatch() {
        when(client.queryTransaction(any(), any())).thenReturn(gateway(Map.of(
                "vnp_ResponseCode", "00", "vnp_TransactionStatus", "00", "vnp_Amount", "100"), true));
        assertFalse(service.reconcile(payment.getId(), null).isMatched());
    }

    @Test void expiredPendingPaymentUnknownToVnpayBecomesFailedSoSeatsAreReleased() {
        payment.setStatus(PaymentStatus.PENDING);
        when(bookingAccess.paymentDeadline(bookingId)).thenReturn(Instant.now().minusSeconds(600));
        when(client.queryTransaction(any(), any())).thenReturn(gateway(Map.of(
                "vnp_ResponseCode", "91", "vnp_Message", "Khong tim thay giao dich"), true));

        ReconcileResponse result = service.reconcile(payment.getId(), null);

        assertEquals(PaymentStatus.FAILED, payment.getStatus());
        assertEquals(PaymentStatus.FAILED, result.getLocalStatus());
        assertTrue(result.isMatched());
        assertEquals(1, payment.getPaymentLogs().size());
    }

    @Test void pendingPaymentInsidePaymentWindowIsNeverFailed() {
        payment.setStatus(PaymentStatus.PENDING);
        // Khách có thể vẫn đang ở trang VNPay: chưa quá hạn + thời gian chờ thì không kết luận
        when(bookingAccess.paymentDeadline(bookingId)).thenReturn(Instant.now().minusSeconds(30));
        when(client.queryTransaction(any(), any())).thenReturn(gateway(Map.of("vnp_ResponseCode", "91"), true));

        service.reconcile(payment.getId(), null);

        assertEquals(PaymentStatus.PENDING, payment.getStatus());
    }

    @Test void ambiguousGatewayStatusKeepsPendingForManualReview() {
        payment.setStatus(PaymentStatus.PENDING);
        when(bookingAccess.paymentDeadline(bookingId)).thenReturn(Instant.now().minusSeconds(600));
        // 04 = giao dịch đảo: khách có thể đã bị trừ tiền
        when(client.queryTransaction(any(), any())).thenReturn(gateway(Map.of(
                "vnp_ResponseCode", "00", "vnp_TransactionStatus", "04", "vnp_Amount", "11000000"), true));

        service.reconcile(payment.getId(), null);
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
    }

    @Test void expiredPendingPaymentThatVnpayMarkedPaidIsNotFailed() {
        payment.setStatus(PaymentStatus.PENDING);
        when(bookingAccess.paymentDeadline(bookingId)).thenReturn(Instant.now().minusSeconds(600));
        when(client.queryTransaction(any(), any())).thenReturn(gateway(Map.of(
                "vnp_ResponseCode", "00", "vnp_TransactionStatus", "00", "vnp_Amount", "11000000"), true));

        assertFalse(service.reconcile(payment.getId(), null).isMatched());
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
    }

    @Test void adminCanFailExpiredPendingPaymentWhenVnpayCannotAnswer() {
        payment.setStatus(PaymentStatus.PENDING);
        when(bookingAccess.paymentDeadline(bookingId)).thenReturn(Instant.now().minusSeconds(600));
        // Merchant sandbox: querydr trả 99 cho mọi yêu cầu nên đối soát tự động không kết luận được
        when(client.queryTransaction(any(), any())).thenReturn(gateway(Map.of(
                "vnp_ResponseCode", "99", "vnp_Message", "Unexpected error"), true));

        PaymentAdminResponse result = service.markFailedManually(
                payment.getId(), "Đã kiểm tra Merchant Admin, khách chưa trả tiền", "admin1", "127.0.0.1");

        assertEquals(PaymentStatus.FAILED, payment.getStatus());
        assertEquals(PaymentStatus.FAILED, result.getStatus());
        String log = payment.getPaymentLogs().get(payment.getPaymentLogs().size() - 1).getDescription();
        assertTrue(log.startsWith("MANUAL FAIL bởi admin1"), log);
        assertTrue(log.contains("mã 99"), log);
    }

    @Test void adminCanFailExpiredPendingPaymentWhenVnpayQueryThrows() {
        payment.setStatus(PaymentStatus.PENDING);
        when(bookingAccess.paymentDeadline(bookingId)).thenReturn(Instant.now().minusSeconds(600));
        when(client.queryTransaction(any(), any())).thenThrow(new IllegalStateException("timeout"));

        service.markFailedManually(payment.getId(), "VNPay không phản hồi, đã kiểm tra tay", "admin1", null);
        assertEquals(PaymentStatus.FAILED, payment.getStatus());
    }

    @Test void adminCannotFailPaymentInsidePaymentWindow() {
        payment.setStatus(PaymentStatus.PENDING);
        // Hạn thanh toán vừa qua 30 giây, chưa hết 2 phút chờ: khách có thể vẫn đang nhập OTP
        when(bookingAccess.paymentDeadline(bookingId)).thenReturn(Instant.now().minusSeconds(30));

        assertThrows(BusinessException.class, () -> service.markFailedManually(
                payment.getId(), "Khách báo đã đóng trang thanh toán", "admin1", null));
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
        verify(client, never()).queryTransaction(any(), any());
    }

    @Test void adminCannotFailPaymentThatVnpayConfirmsPaid() {
        payment.setStatus(PaymentStatus.PENDING);
        when(bookingAccess.paymentDeadline(bookingId)).thenReturn(Instant.now().minusSeconds(600));
        when(client.queryTransaction(any(), any())).thenReturn(gateway(Map.of(
                "vnp_ResponseCode", "00", "vnp_TransactionStatus", "00", "vnp_Amount", "11000000"), true));

        assertThrows(BusinessException.class, () -> service.markFailedManually(
                payment.getId(), "Đã kiểm tra Merchant Admin, khách chưa trả tiền", "admin1", null));
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
    }

    @Test void adminCannotFailNonPendingPaymentOrWithoutReason() {
        // payment mặc định là SUCCESS
        assertThrows(BusinessException.class, () -> service.markFailedManually(
                payment.getId(), "Đã kiểm tra Merchant Admin, khách chưa trả tiền", "admin1", null));
        assertEquals(PaymentStatus.SUCCESS, payment.getStatus());

        payment.setStatus(PaymentStatus.PENDING);
        when(bookingAccess.paymentDeadline(bookingId)).thenReturn(Instant.now().minusSeconds(600));
        assertThrows(BusinessException.class, () -> service.markFailedManually(payment.getId(), "  ngắn ", "admin1", null));
        assertThrows(BusinessException.class, () -> service.markFailedManually(payment.getId(), null, "admin1", null));
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
        verify(client, never()).queryTransaction(any(), any());
    }

    @Test void transactionDateComesFromTxnRefTimestampInVietnamTime() {
        // 1795000000000 ms = 2026-11-18T11:06:40Z = 18:06:40 giờ VN
        assertEquals("20261118180640", VnpayMerchantClient.transactionDate(payment));
        payment.setTransactionId("legacy");
        payment.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        assertEquals("20260101070000", VnpayMerchantClient.transactionDate(payment));
        assertEquals("14123456", VnpayMerchantClient.gatewayTransactionNo(
                Payment.builder().raw("VNPAY_TRANS_NO:14123456").build()));
        assertEquals("", VnpayMerchantClient.gatewayTransactionNo(Payment.builder().raw("https://pay-url").build()));
    }
}
