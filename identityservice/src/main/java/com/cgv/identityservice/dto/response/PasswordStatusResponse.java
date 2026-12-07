package com.cgv.identityservice.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PasswordStatusResponse {
    /** Tài khoản đã có mật khẩu trên Keycloak chưa (tài khoản tạo bằng Google thì chưa). */
    boolean hasPassword;
    /** Nhà cung cấp đăng nhập đã liên kết, vd ["google"]. */
    List<String> linkedProviders;
}
