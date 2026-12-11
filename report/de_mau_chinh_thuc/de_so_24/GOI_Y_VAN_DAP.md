# Gợi ý chấm và vấn đáp – Đề số 24 (đọc SAU khi tự giải)

Lời giải nằm trong `dap_an/`. Output trong `DE_SO_24.md` được script lấy trực tiếp từ việc chạy lời giải.

## Đề bám tài liệu "các tầng" thế nào
| Phần | Tầng | Bám vào source/báo cáo |
|---|---|---|
| A | **Tầng 1 – CHỌN THÊM: Spring Security** (JWT Keycloak, SecurityFilterChain, method security); Tầng 2: bảo mật (OWASP – Broken Access Control) | `bookingservice/.../config/SecurityConfig.java`, `CustomAuthoritiesConverter.java`, `JwtAuthenticationEntryPoint`, `@PreAuthorize` trong `BookingController`, báo cáo 2.3 + 2.5 |
| B | Tầng 3 – C2 Redis (bộ đếm có TTL, chống lạm dụng) | `SeatLockServiceImpl.reportExpiredLock` + đầu `lockSeats`, `application-dev.yml` (`cooldown-enabled`) |

## Bẫy hay gặp
| Dòng | Lời giải sai | Hậu quả |
|---|---|---|
| A-1 | Thêm `"ROLE_"` khi convert | Mọi `hasAnyAuthority('SUPER_ADMIN')` thành 403 |
| A-2 | Ép kiểu `(Map) claims.get(...)` không kiểm | `NullPointerException`/`ClassCastException` với token service account |
| A-5 | Kiểm `permitAll` **trước** khi kiểm token | Token hết hạn vẫn đi qua endpoint công khai. Spring thật trả 401 |
| A-7 | Không có token cũng trả 403, hoặc sai quyền trả 401 | Lẫn **401** (chưa xác thực) với **403** (đã xác thực, không đủ quyền) |
| A-11 | `hasRole` so trực tiếp `'SUPER_ADMIN'` | Trả 200, sai so với Spring: `hasRole` luôn so với `ROLE_SUPER_ADMIN` |
| B-5 | `ttl / 60` (làm tròn xuống) | Còn 30 giây báo "0 phút" |
| B-8 | Không gia hạn TTL bộ đếm | Bộ đếm sống mãi; sau một ngày lỡ 1 lần cũng bị phạt |
| B-1 | Không kiểm cờ `cooldownEnabled` | Phạt người dùng khi tính năng đang tắt |

## Câu hỏi vấn đáp gợi ý
1. **(Tự kiểm Tầng 1, Security)** Dòng 11: vì sao dự án dùng `hasAnyAuthority` chứ không dùng `hasRole`? Muốn dùng `hasRole` thì sửa ở đâu? (Converter thêm `ROLE_` hoặc `JwtGrantedAuthoritiesConverter.setAuthorityPrefix("ROLE_")`.)
2. Ai kiểm chữ ký JWT? Service lấy public key của Keycloak qua JWKS (`issuer-uri`/`jwk-set-uri`). Keycloak chết thì service đã cache key còn kiểm được không?
3. **Điểm yếu thật (README nêu):** khóa tài khoản trên Keycloak **không** thu hồi JWT đã phát. Token vẫn dùng được tới `exp`. Giải pháp? (Access token ngắn hạn, introspection, danh sách đen token trong Redis.)
4. `PUBLIC_ENDPOINTS` có `/actuator/**` (dòng 12). Lộ `/actuator/env`, `/actuator/heapdump` thì nguy hiểm thế nào? Nên giới hạn ở `health`/`info`.
5. Vì sao `csrf().disable()` và `SessionCreationPolicy.STATELESS` hợp lý cho API dùng JWT?
6. **(Phần B)** Cooldown dùng `getExpire` rồi mới `lockSeats`: hai request song song có lọt không? Liên hệ Lua (đề 8, đề 10).
7. Cooldown đang tắt mặc định. Bật lên có rủi ro gì? (Người dùng mạng chập chờn bị phạt oan; client cần gọi `/report-expired` đúng lúc.)
