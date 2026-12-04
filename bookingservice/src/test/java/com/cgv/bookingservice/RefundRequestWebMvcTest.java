package com.cgv.bookingservice;

import com.cgv.bookingservice.config.SecurityConfig;
import com.cgv.bookingservice.controller.BookingController;
import com.cgv.bookingservice.exception.GlobalExceptionHandler;
import com.cgv.bookingservice.service.BookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BookingController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class RefundRequestWebMvcTest {
    @Autowired MockMvc mvc;
    @MockitoBean BookingService service;
    @MockitoBean JwtDecoder decoder;

    void token(String value, String subject, List<String> roles) {
        when(decoder.decode(value)).thenReturn(Jwt.withTokenValue(value).header("alg", "RS256").subject(subject)
                .claim("preferred_username", subject).claim("realm_access", Map.of("roles", roles)).build());
    }

    @Test void customerRequestUsesJwtSubjectAndNeedsReason() throws Exception {
        token("member", "member-1", List.of("MEMBER_USER"));
        UUID id = UUID.randomUUID();
        mvc.perform(post("/bookings/" + id + "/refund-request").header("Authorization", "Bearer member")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Bận đột xuất\"}"))
                .andExpect(status().isOk());
        verify(service).requestRefund(eq(id), eq("member-1"), eq("Bận đột xuất"));

        mvc.perform(post("/bookings/" + id + "/refund-request").header("Authorization", "Bearer member")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest());
        verifyNoMoreInteractions(service);
    }

    @Test void anonymousCannotRequestRefund() throws Exception {
        mvc.perform(post("/bookings/" + UUID.randomUUID() + "/refund-request")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void onlyRefundRolesCanRejectRequest() throws Exception {
        UUID id = UUID.randomUUID();
        token("member", "member-1", List.of("MEMBER_USER"));
        mvc.perform(post("/bookings/admin/refund-request/" + id + "/reject").header("Authorization", "Bearer member")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"Không hợp lệ\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);

        token("manager", "manager-1", List.of("CINEMA_MANAGER"));
        mvc.perform(post("/bookings/admin/refund-request/" + id + "/reject").header("Authorization", "Bearer manager")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"Không hợp lệ\"}"))
                .andExpect(status().isOk());
        verify(service).adminRejectRefundRequest(eq(id), eq("Không hợp lệ"));
    }

    /** Role MEMBER_USER trong Keycloak có sẵn ticket:view/ticket:book: không được mở API quản trị. */
    @Test void customerRolesFromKeycloakCannotUseStaffEndpoints() throws Exception {
        token("customer", "member-1", List.of("MEMBER_USER", "ticket:view", "ticket:book"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/bookings/admin/search")
                .header("Authorization", "Bearer customer")).andExpect(status().isForbidden());
        mvc.perform(post("/bookings/admin/check-in/" + UUID.randomUUID())
                .header("Authorization", "Bearer customer")).andExpect(status().isForbidden());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/bookings/admin/statistics")
                .header("Authorization", "Bearer customer")).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test void checkInPassesStaffNameFromJwt() throws Exception {
        token("staff", "staff01", List.of("TICKET_STAFF"));
        UUID id = UUID.randomUUID();
        mvc.perform(post("/bookings/admin/check-in/" + id).header("Authorization", "Bearer staff"))
                .andExpect(status().isOk());
        verify(service).adminCheckIn(eq(id), eq("staff01"));
    }
}
