package com.cgv.identityservice.service;

import com.cgv.identityservice.dto.request.ForgotPasswordInitRequest;
import com.cgv.identityservice.dto.request.ForgotPasswordResetRequest;
import com.cgv.identityservice.dto.request.ForgotPasswordVerifyRequest;
import com.cgv.identityservice.dto.response.PasswordResetTokenResponse;

public interface PasswordResetService {
    /** Gửi OTP nếu email có tài khoản; luôn trả về như nhau để không lộ email nào đã đăng ký. */
    void requestOtp(ForgotPasswordInitRequest request);

    /** Đổi OTP đúng lấy token đặt lại mật khẩu dùng một lần. */
    PasswordResetTokenResponse verifyOtp(ForgotPasswordVerifyRequest request);

    /** Đặt mật khẩu mới trên Keycloak và đăng xuất mọi phiên cũ. */
    void resetPassword(ForgotPasswordResetRequest request);
}
