package com.cgv.notificationservice.service;

public interface EmailService {
    void sendOtpEmail(String toEmail, String otp);
    /** OTP đặt lại mật khẩu: nội dung riêng, không dùng template đăng ký. */
    void sendPasswordResetOtp(String toEmail, String otp, String subject);
    void sendTicket(com.cgv.commondto.event.BookingConfirmedEvent booking);
}
