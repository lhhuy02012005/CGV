package com.cgv.identityservice;

import com.cgv.commondto.exception.BusinessException;
import com.cgv.identityservice.dto.request.RefreshTokenRequest;
import com.cgv.identityservice.dto.response.AuthenticationResponse;
import com.cgv.identityservice.mapper.UserMapper;
import com.cgv.identityservice.repository.MemberShipTierRepository;
import com.cgv.identityservice.repository.UserRepository;
import com.cgv.identityservice.repository.httpclient.KeycloakClient;
import com.cgv.identityservice.service.impl.AuthenticationServiceImpl;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** /auth/refresh: token hết hạn phải ra 401 (trước đây RuntimeException → 500). */
@ExtendWith(MockitoExtension.class)
class RefreshTokenTest {
    @Mock UserRepository users;
    @Mock MemberShipTierRepository tiers;
    @Mock JwtDecoder jwtDecoder;
    @Mock KeycloakClient keycloak;
    @Mock UserMapper mapper;
    @Mock RedisTemplate<String, Object> redis;
    @Mock KafkaTemplate<String, Object> kafka;
    @InjectMocks AuthenticationServiceImpl service;

    @BeforeEach void setUp() {
        ReflectionTestUtils.setField(service, "realm", "test-realm");
        ReflectionTestUtils.setField(service, "clientId", "test-client");
        ReflectionTestUtils.setField(service, "clientSecret", "test-secret");
    }

    private static FeignException keycloakError(int status, String body) {
        Request request = Request.create(Request.HttpMethod.POST, "http://keycloak/token", Map.of(), null,
                StandardCharsets.UTF_8, null);
        return FeignException.errorStatus("KeycloakClient#exchangeToken",
                feign.Response.builder().status(status).reason("x").request(request)
                        .body(body, StandardCharsets.UTF_8).headers(Map.of()).build());
    }

    private static RefreshTokenRequest req(String token) {
        return RefreshTokenRequest.builder().refreshToken(token).build();
    }

    @Test void expiredRefreshTokenIs401() {
        when(keycloak.exchangeToken(eq("test-realm"), anyMap())).thenThrow(
                keycloakError(400, "{\"error\":\"invalid_grant\",\"error_description\":\"Token is not active\"}"));
        BusinessException e = assertThrows(BusinessException.class, () -> service.refreshToken(req("expired")));
        assertEquals(HttpStatus.UNAUTHORIZED, e.getStatus());
        assertEquals(1006, e.getCode());
    }

    @Test void keycloakOutageIsNotReportedAsExpiredSession() {
        when(keycloak.exchangeToken(eq("test-realm"), anyMap())).thenThrow(keycloakError(503, "down"));
        BusinessException e = assertThrows(BusinessException.class, () -> service.refreshToken(req("valid")));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, e.getStatus());
    }

    @Test void missingRefreshTokenIs400WithoutCallingKeycloak() {
        BusinessException e = assertThrows(BusinessException.class, () -> service.refreshToken(req(" ")));
        assertEquals(HttpStatus.BAD_REQUEST, e.getStatus());
        assertThrows(BusinessException.class, () -> service.refreshToken(req(null)));
        verifyNoInteractions(keycloak);
    }

    @Test void validRefreshTokenReturnsNewTokens() {
        when(keycloak.exchangeToken(eq("test-realm"), argThat(b ->
                "refresh_token".equals(b.get("grant_type")) && "valid".equals(b.get("refresh_token")))))
                .thenReturn(JsonMapper.builder().build().readTree(
                        "{\"access_token\":\"new-access\",\"refresh_token\":\"new-refresh\",\"expires_in\":300}"));
        AuthenticationResponse res = service.refreshToken(req("valid"));
        assertEquals("new-access", res.getAccessToken());
        assertEquals("new-refresh", res.getRefreshToken());
        assertEquals(300, res.getExpiresIn());
        assertTrue(res.isAuthenticated());
    }
}
