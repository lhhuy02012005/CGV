package com.cgv.notificationservice;

import com.cgv.commondto.event.NotificationEvent;
import com.cgv.notificationservice.consumer.NotificationConsumer;
import com.cgv.notificationservice.service.EmailService;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.Acknowledgment;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class OtpNotificationTest {
    @Test
    void registrationOtpKeepsUsingTheBrevoTemplate() {
        EmailService email = mock(EmailService.class);
        Acknowledgment ack = mock(Acknowledgment.class);

        new NotificationConsumer(email).handleNotification(
                NotificationEvent.builder().email("new@example.com").otp("123456").build(), ack);

        verify(email).sendOtpEmail("new@example.com", "123456");
        verify(email, never()).sendPasswordResetOtp(anyString(), anyString(), anyString());
        verify(ack).acknowledge();
    }

    @Test
    void eventWithSubjectIsSentAsPasswordResetEmail() {
        EmailService email = mock(EmailService.class);
        Acknowledgment ack = mock(Acknowledgment.class);

        new NotificationConsumer(email).handleNotification(NotificationEvent.builder()
                .email("member@example.com").otp("654321").subject("CGV - Mã đặt lại mật khẩu").build(), ack);

        var order = inOrder(email, ack);
        order.verify(email).sendPasswordResetOtp("member@example.com", "654321", "CGV - Mã đặt lại mật khẩu");
        order.verify(ack).acknowledge();
        verify(email, never()).sendOtpEmail(anyString(), anyString());
    }
}
