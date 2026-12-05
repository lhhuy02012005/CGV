package com.cgv.identityservice;

import com.cgv.commondto.event.NotificationEvent;
import com.cgv.commondto.exception.BusinessException;
import com.cgv.identityservice.dto.request.ForgotPasswordInitRequest;
import com.cgv.identityservice.dto.request.ForgotPasswordResetRequest;
import com.cgv.identityservice.dto.request.ForgotPasswordVerifyRequest;
import com.cgv.identityservice.entity.User;
import com.cgv.identityservice.repository.UserRepository;
import com.cgv.identityservice.repository.httpclient.KeycloakClient;
import com.cgv.identityservice.service.impl.PasswordResetServiceImpl;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PasswordResetTest {
    @Mock UserRepository users;
    @Mock KeycloakClient keycloak;
    @Mock RedisTemplate<String, Object> redis;
    @Mock ValueOperations<String, Object> values;
    @Mock KafkaTemplate<String, Object> kafka;
    @InjectMocks PasswordResetServiceImpl service;

    private static final String EMAIL = "reset-test@example.invalid";
    private static final User USER = User.builder().id("kc-user-1").email(EMAIL).build();

    @BeforeEach void setUp() {
        ReflectionTestUtils.setField(service, "realm", "test-realm");
        ReflectionTestUtils.setField(service, "clientId", "test-client");
        ReflectionTestUtils.setField(service, "clientSecret", "test-secret");
        ReflectionTestUtils.setField(service, "resendCooldownSeconds", 30L);
        when(redis.opsForValue()).thenReturn(values);
    }

    // ── Bước 1: gửi mã ──

    @Test void existingEmailGetsOtpStoredAndMailed() {
        when(values.setIfAbsent(eq("RESET_OTP_COOLDOWN:" + EMAIL), any(), any(Duration.class))).thenReturn(true);
        when(users.findFirstByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(USER));

        service.requestOtp(new ForgotPasswordInitRequest("  Reset-Test@Example.INVALID "));

        verify(values).set(eq("RESET_OTP:" + EMAIL), argThat(o -> o.toString().matches("\\d{6}")), eq(Duration.ofMinutes(5)));
        verify(kafka).send(eq("notification.send"), argThat(e -> e instanceof NotificationEvent ev
                && EMAIL.equals(ev.getEmail()) && ev.getOtp().matches("\\d{6}") && ev.getSubject() != null));
    }

    @Test void unknownEmailIsSilentlyIgnored() {
        when(values.setIfAbsent(anyString(), any(), any(Duration.class))).thenReturn(true);
        when(users.findFirstByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> service.requestOtp(new ForgotPasswordInitRequest(EMAIL)));
        verify(values, never()).set(anyString(), any(), any(Duration.class));
        verifyNoInteractions(kafka);
    }

    @Test void secondRequestWithinCooldownIsRejectedBeforeLookingUpTheUser() {
        when(values.setIfAbsent(anyString(), any(), any(Duration.class))).thenReturn(false);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.requestOtp(new ForgotPasswordInitRequest(EMAIL)));
        assertEquals(429, ex.getStatus().value());
        verifyNoInteractions(users, kafka);
    }

    // ── Bước 2: xác thực mã ──

    @Test void correctOtpIsConsumedAndExchangedForResetToken() {
        when(values.get("RESET_OTP:" + EMAIL)).thenReturn("123456");

        var result = service.verifyOtp(new ForgotPasswordVerifyRequest(EMAIL, "123456"));

        assertNotNull(result.getResetToken());
        assertEquals(600, result.getExpiresIn());
        verify(redis).delete("RESET_OTP:" + EMAIL);
        verify(values).set("RESET_TOKEN:" + EMAIL, result.getResetToken(), Duration.ofMinutes(10));
    }

    @Test void wrongOtpCountsAttemptAndKeepsCode() {
        when(values.get("RESET_OTP:" + EMAIL)).thenReturn("123456");
        when(values.increment("RESET_OTP_ATTEMPTS:" + EMAIL)).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.verifyOtp(new ForgotPasswordVerifyRequest(EMAIL, "000000")));
        assertTrue(ex.getMessage().contains("Còn 4 lần"));
        verify(redis, never()).delete("RESET_OTP:" + EMAIL);
        verify(values, never()).set(startsWith("RESET_TOKEN:"), any(), any(Duration.class));
    }

    @Test void fifthWrongAttemptBurnsTheOtp() {
        when(values.get("RESET_OTP:" + EMAIL)).thenReturn("123456");
        when(values.increment("RESET_OTP_ATTEMPTS:" + EMAIL)).thenReturn(5L);

        assertThrows(BusinessException.class, () -> service.verifyOtp(new ForgotPasswordVerifyRequest(EMAIL, "000000")));
        verify(redis).delete("RESET_OTP:" + EMAIL);
    }

    @Test void expiredOtpIsRejected() {
        when(values.get("RESET_OTP:" + EMAIL)).thenReturn(null);
        assertThrows(BusinessException.class, () -> service.verifyOtp(new ForgotPasswordVerifyRequest(EMAIL, "123456")));
    }

    // ── Bước 3: đặt mật khẩu mới ──

    @Test void validTokenResetsPasswordInKeycloakAndRevokesSessions() {
        when(values.get("RESET_TOKEN:" + EMAIL)).thenReturn("tok-1");
        when(users.findFirstByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(USER));
        when(keycloak.exchangeToken(eq("test-realm"), anyMap()))
                .thenReturn(JsonMapper.builder().build().readTree("{\"access_token\":\"admin\"}"));

        service.resetPassword(new ForgotPasswordResetRequest(EMAIL, "tok-1", "new-pass-123"));

        verify(keycloak).resetPassword(eq("Bearer admin"), eq("test-realm"), eq("kc-user-1"),
                argThat((Map<String, ?> m) -> "new-pass-123".equals(m.get("value")) && Boolean.FALSE.equals(m.get("temporary"))));
        verify(redis).delete("RESET_TOKEN:" + EMAIL);
        verify(keycloak).logoutUser("Bearer admin", "test-realm", "kc-user-1");
    }

    @Test void wrongTokenNeverTouchesKeycloak() {
        when(values.get("RESET_TOKEN:" + EMAIL)).thenReturn("tok-1");

        assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordResetRequest(EMAIL, "forged", "new-pass-123")));
        verifyNoInteractions(keycloak);
    }

    @Test void rejectedPasswordKeepsTokenForRetry() {
        when(values.get("RESET_TOKEN:" + EMAIL)).thenReturn("tok-1");
        when(users.findFirstByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(USER));
        when(keycloak.exchangeToken(eq("test-realm"), anyMap()))
                .thenReturn(JsonMapper.builder().build().readTree("{\"access_token\":\"admin\"}"));
        doThrow(mock(FeignException.class)).when(keycloak).resetPassword(any(), any(), any(), any());

        assertThrows(BusinessException.class,
                () -> service.resetPassword(new ForgotPasswordResetRequest(EMAIL, "tok-1", "weak")));
        verify(redis, never()).delete("RESET_TOKEN:" + EMAIL);
    }
}
