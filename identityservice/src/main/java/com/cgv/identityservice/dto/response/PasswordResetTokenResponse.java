package com.cgv.identityservice.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PasswordResetTokenResponse {
    /** Token dùng một lần cho bước đặt mật khẩu mới. */
    String resetToken;
    /** Số giây token còn hiệu lực. */
    long expiresIn;
}
