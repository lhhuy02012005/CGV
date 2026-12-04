package com.cgv.identityservice;

import com.cgv.identityservice.config.SecurityConfig;
import com.cgv.identityservice.controller.MemberShipTierController;
import com.cgv.identityservice.exception.GlobalExceptionHandler;
import com.cgv.identityservice.service.MemberShipTierService;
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

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Chỉ SUPER_ADMIN được tạo/sửa/xóa hạng thành viên (khách hàng không được tự đổi mức chi tiêu). */
@WebMvcTest(MemberShipTierController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class MembershipTierPermissionWebMvcTest {
    @Autowired MockMvc mvc;
    @MockitoBean MemberShipTierService service;
    @MockitoBean JwtDecoder decoder;

    static final String BODY = "{\"code\":\"GOLD\",\"name\":\"Vàng\",\"minSpend\":0}";

    String token(String role) {
        String value = "token-" + role;
        when(decoder.decode(value)).thenReturn(Jwt.withTokenValue(value).header("alg", "RS256").subject("u-" + role)
                .claim("realm_access", Map.of("roles", List.of(role))).build());
        return "Bearer " + value;
    }

    @Test void memberCannotChangeTiers() throws Exception {
        String member = token("MEMBER_USER");
        mvc.perform(put("/membership-tiers/GOLD").header("Authorization", member)
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
        mvc.perform(post("/membership-tiers").header("Authorization", member)
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
        mvc.perform(delete("/membership-tiers/GOLD").header("Authorization", member)).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test void superAdminCanUpdateTier() throws Exception {
        mvc.perform(put("/membership-tiers/GOLD").header("Authorization", token("SUPER_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isOk());
        verify(service).updateTier(eq("GOLD"), any());
    }
}
