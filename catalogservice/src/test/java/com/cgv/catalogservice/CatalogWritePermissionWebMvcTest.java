package com.cgv.catalogservice;

import com.cgv.catalogservice.config.JwtAuthenticationEntryPoint;
import com.cgv.catalogservice.config.SecurityConfig;
import com.cgv.catalogservice.controller.ArticleController;
import com.cgv.catalogservice.controller.GenreController;
import com.cgv.catalogservice.controller.RoomController;
import com.cgv.catalogservice.controller.SeatTypeController;
import com.cgv.catalogservice.exception.GlobalExceptionHandler;
import com.cgv.catalogservice.service.ArticleService;
import com.cgv.catalogservice.service.GenreService;
import com.cgv.catalogservice.service.RoomService;
import com.cgv.catalogservice.service.SeatTypeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API ghi của catalog phải yêu cầu đúng nhóm quyền; tài khoản khách hàng không được sửa dữ liệu. */
@WebMvcTest(controllers = {RoomController.class, GenreController.class, ArticleController.class, SeatTypeController.class})
@Import({SecurityConfig.class, JwtAuthenticationEntryPoint.class, GlobalExceptionHandler.class})
class CatalogWritePermissionWebMvcTest {
    @Autowired MockMvc mvc;
    @MockitoBean RoomService roomService;
    @MockitoBean GenreService genreService;
    @MockitoBean ArticleService articleService;
    @MockitoBean SeatTypeService seatTypeService;
    @MockitoBean JwtDecoder decoder;

    String token(String role) {
        String value = "token-" + role;
        when(decoder.decode(value)).thenReturn(Jwt.withTokenValue(value).header("alg", "RS256").subject("u-" + role)
                .claim("realm_access", Map.of("roles", List.of(role))).build());
        return "Bearer " + value;
    }

    void expect(String role, String path, ResultMatcher result) throws Exception {
        mvc.perform(delete(path).header("Authorization", token(role))).andExpect(result);
    }

    @Test void memberCannotModifyCatalog() throws Exception {
        expect("MEMBER_USER", "/rooms/" + UUID.randomUUID(), status().isForbidden());
        expect("MEMBER_USER", "/genres/1", status().isForbidden());
        expect("MEMBER_USER", "/articles/" + UUID.randomUUID(), status().isForbidden());
        expect("MEMBER_USER", "/seat-types/VIP", status().isForbidden());
        verifyNoInteractions(roomService, genreService, articleService, seatTypeService);
    }

    @Test void cinemaManagerManagesRoomsButNotMovieContent() throws Exception {
        expect("CINEMA_MANAGER", "/rooms/" + UUID.randomUUID(), status().isOk());
        expect("CINEMA_MANAGER", "/seat-types/VIP", status().isOk());
        expect("CINEMA_MANAGER", "/genres/1", status().isForbidden());
        expect("CINEMA_MANAGER", "/articles/" + UUID.randomUUID(), status().isForbidden());
        verifyNoInteractions(genreService, articleService);
    }

    @Test void contentManagerManagesGenresAndArticlesButNotRooms() throws Exception {
        expect("CONTENT_MANAGER", "/genres/1", status().isOk());
        expect("CONTENT_MANAGER", "/articles/" + UUID.randomUUID(), status().isOk());
        expect("CONTENT_MANAGER", "/rooms/" + UUID.randomUUID(), status().isForbidden());
        verifyNoInteractions(roomService);
    }

    @Test void readsStayPublic() throws Exception {
        mvc.perform(get("/genres")).andExpect(status().isOk());
        mvc.perform(get("/seat-types")).andExpect(status().isOk());
    }
}
