package com.cgv.identityservice.service.impl;

import com.cgv.commondto.event.NotificationEvent;
import com.cgv.commondto.exception.BusinessException;
import com.cgv.commondto.exception.ErrorCode;
import com.cgv.identityservice.dto.request.ForgotPasswordInitRequest;
import com.cgv.identityservice.dto.request.ForgotPasswordResetRequest;
import com.cgv.identityservice.dto.request.ForgotPasswordVerifyRequest;
import com.cgv.identityservice.dto.response.PasswordResetTokenResponse;
import com.cgv.identityservice.entity.User;
import com.cgv.identityservice.repository.UserRepository;
import com.cgv.identityservice.repository.httpclient.KeycloakClient;
import com.cgv.identityservice.service.PasswordResetService;
import feign.FeignException;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Quên mật khẩu: email → OTP (Redis, 5 phút) → token dùng một lần (10 phút) → đặt mật khẩu mới trên Keycloak.
 * <ul>
 *   <li>Không tiết lộ email nào có tài khoản: bước gửi mã luôn trả về như nhau.</li>
 *   <li>Chống dò OTP: sai quá {@code MAX_ATTEMPTS} lần thì mã bị huỷ, phải xin mã mới.</li>
 *   <li>Chống spam email: mỗi email chỉ được xin mã một lần trong {@code resendCooldownSeconds}.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j(topic = "PASSWORD-RESET")
public class PasswordResetServiceImpl implements PasswordResetService {
    UserRepository userRepository;
    KeycloakClient keycloakClient;
    RedisTemplate<String, Object> redisTemplate;
    KafkaTemplate<String, Object> kafkaTemplate;

    static String OTP_KEY_PREFIX = "RESET_OTP:";
    static String ATTEMPT_KEY_PREFIX = "RESET_OTP_ATTEMPTS:";
    static String COOLDOWN_KEY_PREFIX = "RESET_OTP_COOLDOWN:";
    static String TOKEN_KEY_PREFIX = "RESET_TOKEN:";
    static String NOTIFICATION_SEND_TOPIC = "notification.send";
    static String EMAIL_SUBJECT = "CGV - Mã đặt lại mật khẩu";
    static int MAX_ATTEMPTS = 5;
    static Duration OTP_TTL = Duration.ofMinutes(5);
    static Duration TOKEN_TTL = Duration.ofMinutes(10);
    static SecureRandom RANDOM = new SecureRandom();

    @NonFinal
    @Value("${password-reset.resend-cooldown-seconds:30}")
    long resendCooldownSeconds;

    @NonFinal
    @Value("${keycloak.realm:cgv-realm}")
    String realm;

    @NonFinal
    @Value("${keycloak.client-id:CGV_App}")
    String clientId;

    @NonFinal
    @Value("${keycloak.client-secret}")
    String clientSecret;

    @Override
    public void requestOtp(ForgotPasswordInitRequest request) {
        String email = normalize(request.getEmail());

        // Áp dụng cho mọi email (kể cả không tồn tại) để thời gian chờ không làm lộ tài khoản.
        Boolean firstRequest = redisTemplate.opsForValue()
                .setIfAbsent(COOLDOWN_KEY_PREFIX + email, "1", Duration.ofSeconds(resendCooldownSeconds));
        if (!Boolean.TRUE.equals(firstRequest)) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS,
                    "Bạn vừa yêu cầu mã, vui lòng đợi " + resendCooldownSeconds + " giây rồi thử lại.");
        }

        User user = userRepository.findFirstByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            log.info("Yêu cầu đặt lại mật khẩu cho email chưa đăng ký, bỏ qua");
            return;
        }

        String otp = String.format("%06d", RANDOM.nextInt(1_000_000));
        redisTemplate.opsForValue().set(OTP_KEY_PREFIX + email, otp, OTP_TTL);
        redisTemplate.delete(ATTEMPT_KEY_PREFIX + email);
        redisTemplate.delete(TOKEN_KEY_PREFIX + email);

        kafkaTemplate.send(NOTIFICATION_SEND_TOPIC, NotificationEvent.builder()
                .email(user.getEmail())
                .otp(otp)
                .subject(EMAIL_SUBJECT)
                .build());
        log.info("Đã tạo OTP đặt lại mật khẩu cho user {}", user.getId());
    }

    @Override
    public PasswordResetTokenResponse verifyOtp(ForgotPasswordVerifyRequest request) {
        String email = normalize(request.getEmail());
        String otpKey = OTP_KEY_PREFIX + email;
        String attemptKey = ATTEMPT_KEY_PREFIX + email;

        Object stored = redisTemplate.opsForValue().get(otpKey);
        if (stored == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Mã OTP đã hết hạn hoặc không tồn tại. Vui lòng yêu cầu mã mới.");
        }

        if (!constantTimeEquals(stored.toString(), request.getOtp())) {
            Long attempts = redisTemplate.opsForValue().increment(attemptKey);
            if (attempts != null && attempts == 1) {
                redisTemplate.expire(attemptKey, OTP_TTL);
            }
            long used = attempts == null ? MAX_ATTEMPTS : attempts;
            if (used >= MAX_ATTEMPTS) {
                redisTemplate.delete(otpKey);
                redisTemplate.delete(attemptKey);
                throw new BusinessException(ErrorCode.BAD_REQUEST,
                        "Bạn đã nhập sai quá " + MAX_ATTEMPTS + " lần. Vui lòng yêu cầu mã mới.");
            }
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "Mã OTP không chính xác. Còn " + (MAX_ATTEMPTS - used) + " lần thử.");
        }

        redisTemplate.delete(otpKey);
        redisTemplate.delete(attemptKey);
        String token = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(TOKEN_KEY_PREFIX + email, token, TOKEN_TTL);
        return PasswordResetTokenResponse.builder()
                .resetToken(token)
                .expiresIn(TOKEN_TTL.toSeconds())
                .build();
    }

    @Override
    public void resetPassword(ForgotPasswordResetRequest request) {
        String email = normalize(request.getEmail());
        String tokenKey = TOKEN_KEY_PREFIX + email;

        Object stored = redisTemplate.opsForValue().get(tokenKey);
        if (stored == null || !constantTimeEquals(stored.toString(), request.getResetToken())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "Phiên đặt lại mật khẩu đã hết hạn. Vui lòng làm lại từ bước nhập email.");
        }

        User user = userRepository.findFirstByEmailIgnoreCase(email)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_EXISTED, "Không tìm thấy tài khoản"));

        String adminToken = adminToken();
        try {
            keycloakClient.resetPassword(adminToken, realm, user.getId(), Map.of(
                    "type", "password", "value", request.getNewPassword(), "temporary", false));
        } catch (FeignException e) {
            // Giữ token để người dùng thử mật khẩu khác mà không phải nhập lại OTP.
            log.warn("Keycloak từ chối mật khẩu mới cho user {}: HTTP {}", user.getId(), e.status());
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Mật khẩu mới không đạt chính sách bảo mật của hệ thống");
        }
        redisTemplate.delete(tokenKey);

        // Mật khẩu đã đổi: thu hồi mọi phiên đăng nhập cũ. Lỗi ở đây không làm hỏng việc đổi mật khẩu.
        try {
            keycloakClient.logoutUser(adminToken, realm, user.getId());
        } catch (Exception e) {
            log.warn("Không đăng xuất được các phiên cũ của user {}: {}", user.getId(), e.getMessage());
        }
        log.info("User {} đã đặt lại mật khẩu", user.getId());
    }

    @Override
    public com.cgv.identityservice.dto.response.PasswordStatusResponse getPasswordStatus(String userId) {
        String token = adminToken();
        List<String> providers = keycloakClient.getFederatedIdentities(token, realm, userId).stream()
                .map(identity -> String.valueOf(identity.get("identityProvider")))
                .toList();
        return com.cgv.identityservice.dto.response.PasswordStatusResponse.builder()
                .hasPassword(hasPassword(token, userId))
                .linkedProviders(providers)
                .build();
    }

    @Override
    public void requestSetPasswordOtp(String userId) {
        User user = userWithoutPassword(userId, adminToken());
        requestOtp(ForgotPasswordInitRequest.builder().email(user.getEmail()).build());
    }

    @Override
    public void setInitialPassword(String userId, com.cgv.identityservice.dto.request.SetPasswordRequest request) {
        String token = adminToken();
        User user = userWithoutPassword(userId, token);
        String email = normalize(user.getEmail());

        // Dùng lại kiểm tra OTP của luồng quên mật khẩu (giới hạn số lần sai, hết hạn 5 phút)
        verifyOtp(ForgotPasswordVerifyRequest.builder().email(email).otp(request.getOtp()).build());
        redisTemplate.delete(TOKEN_KEY_PREFIX + email);

        try {
            keycloakClient.resetPassword(token, realm, userId, Map.of(
                    "type", "password", "value", request.getNewPassword(), "temporary", false));
        } catch (FeignException e) {
            log.warn("Keycloak từ chối mật khẩu mới cho user {}: HTTP {}", userId, e.status());
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Mật khẩu mới không đạt chính sách bảo mật của hệ thống");
        }
        // Không đăng xuất: người dùng đang tự thao tác trong phiên đăng nhập của mình.
        log.info("User {} đã tạo mật khẩu lần đầu", userId);
    }

    private User userWithoutPassword(String userId, String adminToken) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_EXISTED, "Không tìm thấy tài khoản"));
        if (hasPassword(adminToken, userId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "Tài khoản đã có mật khẩu. Hãy dùng chức năng Đổi mật khẩu.");
        }
        return user;
    }

    private boolean hasPassword(String adminToken, String userId) {
        return keycloakClient.getCredentials(adminToken, realm, userId).stream()
                .anyMatch(credential -> "password".equals(credential.get("type")));
    }

    private String adminToken() {
        JsonNode response = keycloakClient.exchangeToken(realm, Map.of(
                "grant_type", "client_credentials", "client_id", clientId, "client_secret", clientSecret));
        return "Bearer " + response.get("access_token").asText();
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (actual == null) return false;
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }
}
