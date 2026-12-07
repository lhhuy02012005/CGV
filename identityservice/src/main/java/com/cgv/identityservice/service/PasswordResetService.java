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

    /** Tài khoản đã có mật khẩu chưa và đã liên kết những nhà cung cấp đăng nhập nào. */
    com.cgv.identityservice.dto.response.PasswordStatusResponse getPasswordStatus(String userId);

    /** Gửi OTP về email của tài khoản đang đăng nhập để tạo mật khẩu (chỉ khi chưa có mật khẩu). */
    void requestSetPasswordOtp(String userId);

    /** Tạo mật khẩu lần đầu sau khi xác minh OTP; không đăng xuất phiên hiện tại. */
    void setInitialPassword(String userId, com.cgv.identityservice.dto.request.SetPasswordRequest request);
}
