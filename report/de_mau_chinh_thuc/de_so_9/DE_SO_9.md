# CÁC CÔNG NGHỆ LẬP TRÌNH HIỆN ĐẠI – ĐỀ THỰC HÀNH TẠI CHỖ (ĐỀ SỐ 9 – MẪU TỰ LUYỆN)

| | |
|---|---|
| **Dành cho** | Nhóm 6 (Vũ Hồng Vĩnh Khang, Lê Hữu Huy, Nguyễn Văn Khanh) |
| **Công nghệ & Đề tài** | Spring Boot 4.1.1, Java 17, Spring Data JPA (Hibernate), Spring Security (OAuth2 Resource Server / JWT Keycloak), PostgreSQL, Flyway, Redis (Lua), Kafka + Debezium (Outbox/CDC), Elasticsearch, gRPC – TÌM HIỂU SPRING BOOT VÀ ỨNG DỤNG XÂY DỰNG BACKEND CHO HỆ THỐNG ĐẶT VÉ XEM PHIM CINEMATRIX |
| **Thời gian & Môi trường** | 45p (Phần A) + 10p (Phần B) · Java 17+ (javac/java), không cần Spring Boot/PostgreSQL/Kafka. SlugUtils, GenreServiceImpl, GlobalExceptionHandler và BookingConfirmedConsumer được rút gọn thành hàm tĩnh. Chạy `javac -encoding UTF-8 GenreLabExam.java && java GenreLabExam` · CẤM dùng AI |

## 1. Đề bài & Các bước thực hiện (Phần A – 45 phút)

Hoàn thiện chức năng **tra cứu/tạo thể loại phim** của CatalogService theo bài Hands-on Lab "REST Controller & Service" (Phụ lục F):
- `SlugUtils` chuẩn hóa tên tiếng Việt thành slug.
- `GenreServiceImpl` giữ quy tắc nghiệp vụ ở tầng Service và dùng Repository để tra cứu.
- `GlobalExceptionHandler` chuyển ngoại lệ thành 400/404/409 thống nhất, không lộ chi tiết lỗi hệ thống.

1. **TODO 1 – toSlug:**
   - Chuỗi null/toàn khoảng trắng → `IllegalArgumentException("Không thể tạo slug từ chuỗi rỗng")`.
   - Bỏ dấu, đổi `đ`→`d`, chuyển chữ thường. Mỗi cụm ký tự không thuộc `[a-z0-9]` → một dấu `-`. Bỏ `-` ở hai đầu.
   - Kết quả rỗng → `IllegalArgumentException("Không thể tạo slug hợp lệ")`.
2. **TODO 2 – Service:**
   - `resolveByName`: không tìm thấy slug → `EntityNotFoundException`.
   - `createGenre`: tên trùng (không phân biệt hoa thường) hoặc slug trùng → `ResourceConflictException`.
   - **Không gọi Repository với slug rỗng.**
3. **TODO 3 – toResponse:**
   - `IllegalArgumentException` → 400.
   - `EntityNotFoundException` → 404.
   - `ResourceConflictException` → 409.
   - Ba trường hợp trên trả message nghiệp vụ. Còn lại → 500 "Lỗi hệ thống", không trả thông điệp của ngoại lệ gốc.
4. Chạy chương trình và đối chiếu 9 dòng kết quả.

## 2. Dữ liệu đầu vào & Khung mã khởi đầu (Input)

Khung mã tự chứa gồm: `Genre`, `ApiError`, fake `GenreRepository` (sẵn 2 thể loại: *Hành Động*, *Khoa Học Viễn Tưởng*) và harness 9 kịch bản. **Chỉ viết các hàm TODO.**

```java
import java.text.Normalizer; // gợi ý: Normalizer.normalize(s, Normalizer.Form.NFD) rồi bỏ "\p{M}+"
import java.util.*;

public class GenreLabExam {
    // ----- giả lập các lớp của CatalogService (đã viết sẵn) -----
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    static class ResourceConflictException extends RuntimeException { ResourceConflictException(String m) { super(m); } }
    record Genre(int id, String name, String slug) { }
    record ApiError(int status, String error, String message) {
        @Override public String toString() { return "HTTP " + status + " {error=" + error + ", message=" + message + "}"; }
    }
    // fake GenreRepository (Spring Data JPA); KHÔNG được gọi với slug rỗng
    static class FakeGenreRepository {
        final Map<String, Genre> bySlug = new LinkedHashMap<>();
        int nextId = 1;
        private String check(String slug) { if (slug == null || slug.isBlank()) throw new IllegalStateException("repository bị gọi với slug rỗng"); return slug; }
        Optional<Genre> findBySlug(String slug) { return Optional.ofNullable(bySlug.get(check(slug))); }
        boolean existsBySlug(String slug) { return bySlug.containsKey(check(slug)); }
        boolean existsByNameIgnoreCase(String name) { return bySlug.values().stream().anyMatch(g -> g.name().equalsIgnoreCase(name)); }
        Genre save(String name, String slug) { Genre g = new Genre(nextId++, name, check(slug)); bySlug.put(slug, g); return g; }
    }
    static final FakeGenreRepository genreRepository = new FakeGenreRepository();

    // TODO 1 : SlugUtils.toSlug(value)
    // - value null hoặc toàn khoảng trắng -> IllegalArgumentException("Không thể tạo slug từ chuỗi rỗng")
    // - trim, bỏ dấu tiếng Việt (NFD + xóa dấu), đ/Đ -> d/D, chữ thường,
    //   mọi chuỗi ký tự không thuộc [a-z0-9] -> một dấu '-', bỏ '-' ở hai đầu
    // - kết quả rỗng (vd "!!! ???") -> IllegalArgumentException("Không thể tạo slug hợp lệ")
    static String toSlug(String value) { return null; }

    // TODO 2 : GenreServiceImpl (quy tắc nằm ở Service, không ở Controller)
    // resolveByName: slug = toSlug(name); findBySlug -> có thì trả Genre,
    //   rỗng -> EntityNotFoundException("Không tìm thấy thể loại với slug: " + slug)
    // createGenre: existsByNameIgnoreCase(name) -> ResourceConflictException("Thể loại với tên '" + name + "' đã tồn tại");
    //   slug = toSlug(name); existsBySlug(slug) -> ResourceConflictException("Slug '" + slug + "' đã tồn tại");
    //   hợp lệ -> genreRepository.save(name, slug)
    // Lưu ý: repository KHÔNG được gọi với slug rỗng (fake repo sẽ ném IllegalStateException)
    static Genre resolveByName(String name) { return null; }
    static Genre createGenre(String name) { return null; }

    // TODO 3 : GlobalExceptionHandler.toResponse(Throwable)
    // IllegalArgumentException   -> 400, "Bad Request", message của ngoại lệ
    // EntityNotFoundException    -> 404, "Not Found",   message của ngoại lệ
    // ResourceConflictException  -> 409, "Conflict",    message của ngoại lệ
    // còn lại                    -> 500, "Internal Server Error", "Lỗi hệ thống" (KHÔNG trả message gốc)
    static ApiError toResponse(Throwable t) { return null; }

    interface Action { Object run(); }
    static void show(String label, int okStatus, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP " + okStatus + " " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    public static void main(String[] args) {
        genreRepository.save("Hành Động", "hanh-dong");
        genreRepository.save("Khoa Học Viễn Tưởng", "khoa-hoc-vien-tuong");
        show("1 resolve ' Hành Động '", 200, () -> resolveByName(" Hành Động "));
        show("2 resolve 'Khoa   Học viễn-tưởng!'", 200, () -> resolveByName("Khoa   Học viễn-tưởng!"));
        show("3 resolve '   ' (toàn khoảng trắng)", 200, () -> resolveByName("   "));
        show("4 resolve '!!! ???'", 200, () -> resolveByName("!!! ???"));
        show("5 resolve 'Kinh Dị'", 200, () -> resolveByName("Kinh Dị"));
        show("6 create 'Đời Thường'", 201, () -> createGenre("Đời Thường"));
        show("7 create 'HÀNH ĐỘNG'", 201, () -> createGenre("HÀNH ĐỘNG"));
        show("8 create 'Hành-Động'", 201, () -> createGenre("Hành-Động"));
        show("9 lỗi bất ngờ (NullPointerException)", 200, () -> { throw new NullPointerException("jdbc:postgresql://10.0.0.7:5432/cgv"); });
    }
}
```

## 3. Kết quả mong đợi (Output)

Mỗi dòng in kết quả của một kịch bản: thành công (HTTP 200/201 + Genre) hoặc ApiError (HTTP, error, message).

```text
1 resolve ' Hành Động ' -> HTTP 200 Genre[id=1, name=Hành Động, slug=hanh-dong]
2 resolve 'Khoa   Học viễn-tưởng!' -> HTTP 200 Genre[id=2, name=Khoa Học Viễn Tưởng, slug=khoa-hoc-vien-tuong]
3 resolve '   ' (toàn khoảng trắng) -> HTTP 400 {error=Bad Request, message=Không thể tạo slug từ chuỗi rỗng}
4 resolve '!!! ???' -> HTTP 400 {error=Bad Request, message=Không thể tạo slug hợp lệ}
5 resolve 'Kinh Dị' -> HTTP 404 {error=Not Found, message=Không tìm thấy thể loại với slug: kinh-di}
6 create 'Đời Thường' -> HTTP 201 Genre[id=3, name=Đời Thường, slug=doi-thuong]
7 create 'HÀNH ĐỘNG' -> HTTP 409 {error=Conflict, message=Thể loại với tên 'HÀNH ĐỘNG' đã tồn tại}
8 create 'Hành-Động' -> HTTP 409 {error=Conflict, message=Slug 'hanh-dong' đã tồn tại}
9 lỗi bất ngờ (NullPointerException) -> HTTP 500 {error=Internal Server Error, message=Lỗi hệ thống}
```

## B. Phần B – Xác nhận Tầng 3 (+10 phút, làm sau Phần A)

**Kỹ thuật kiểm chứng:** consumer Kafka lũy đẳng. Sự kiện `booking.confirmed` bị giao lại không được trừ lượt voucher hai lần.

Báo cáo (Mục 5.2) ghi: *"Có header chưa đủ làm consumer idempotent. CDC có thể phát lại khi phục hồi, nên tác động nghiệp vụ cần guard hoặc dedup phù hợp."* MarketingService dùng `BookingConfirmedConsumer`:
- Kiểm tra `existsByBookingId`, rồi lưu `PromotionUsage`. Cột `booking_id` có ràng buộc `UNIQUE` (migration V1).
- Sau đó gọi `decrementUsageLimit`.

Kiểm tra `exists` trước khi lưu không loại bỏ được race condition: hai consumer cùng nhận một sự kiện (khi rebalance) đều thấy `exists = false`. Hãy viết `onBookingConfirmed` sao cho:
- Mỗi `bookingId` chỉ trừ lượt **đúng một lần**.
- Đụng `UNIQUE` (SQLSTATE `23505`) được coi là **đã xử lý**: ack, không trừ lượt.
- Lỗi ràng buộc khác (`23503`) **không ack** và ném lại nguyên ngoại lệ gốc để Kafka giao lại hoặc đưa vào DLT.

Lưu ý: đây là mô phỏng bằng fake repository, không phải kiểm thử đồng thời trên Kafka/PostgreSQL thật.

```java
import java.sql.SQLException;
import java.util.*;

public class PromotionUsageExam {
    // ----- giả lập các lớp của MarketingService (đã viết sẵn) -----
    static class DataIntegrityViolationException extends RuntimeException { DataIntegrityViolationException(String m, Throwable cause) { super(m, cause); } } // Spring
    static class ConstraintViolationException extends RuntimeException { ConstraintViolationException(String m, Throwable cause) { super(m, cause); } }     // Hibernate bọc SQLException
    record BookingConfirmedEvent(String bookingId, String promotionId, String userId, long discountAmount) { }
    record PromotionUsage(String bookingId, String promotionId, String userId, long discountApplied) { }
    static class Acknowledgment { int count; void acknowledge() { count++; } } // Kafka: chỉ ack thì offset mới được commit

    // fake promotion_usage: cột booking_id UUID NOT NULL UNIQUE (Marketing V1)
    static class FakeUsageRepo {
        final Map<String, PromotionUsage> rows = new LinkedHashMap<>();
        boolean hideNextExists;  // dựng race: consumer khác vừa lưu SAU khi ta kiểm tra exists
        String forcedSqlState;   // dựng lỗi ràng buộc khác, ví dụ 23503
        boolean existsByBookingId(String bookingId) {
            if (hideNextExists) { hideNextExists = false; return false; }
            return rows.containsKey(bookingId);
        }
        PromotionUsage save(PromotionUsage u) {
            String state = forcedSqlState != null ? forcedSqlState : (rows.containsKey(u.bookingId()) ? "23505" : null);
            if (state != null) throw new DataIntegrityViolationException("could not execute statement",
                    new ConstraintViolationException("constraint violation", new SQLException("violates constraint", state)));
            rows.put(u.bookingId(), u);
            return u;
        }
    }
    // fake PromotionRepository.decrementUsageLimit: UPDATE ... SET usage_limit = usage_limit - 1 WHERE id = ? AND usage_limit > 0
    static class FakePromotionRepo {
        final Map<String, Integer> usageLimit = new HashMap<>();
        int decrementUsageLimit(String id) {
            Integer left = usageLimit.get(id);
            if (left == null || left <= 0) return 0;
            usageLimit.put(id, left - 1);
            return 1;
        }
    }

    // TODO (Phần B - consumer lũy đẳng khi Kafka/CDC giao lại): onBookingConfirmed(usages, promotions, event, ack)
    // - promotionId null -> ack, trả "SKIP"
    // - existsByBookingId(bookingId) -> ack, trả "DUPLICATE" (không trừ lượt)
    // - save PromotionUsage TRƯỚC, rồi mới decrementUsageLimit(promotionId), ack, trả "APPLIED"
    // - save ném DataIntegrityViolationException: duyệt chuỗi getCause() tìm SQLException có SQLState "23505"
    //   -> ack, trả "DUPLICATE"; SQLSTATE khác (vd 23503) -> KHÔNG ack, ném lại CHÍNH e
    static String onBookingConfirmed(FakeUsageRepo usages, FakePromotionRepo promotions, BookingConfirmedEvent event, Acknowledgment ack) { return null; }

    static void show(String label, FakeUsageRepo usages, FakePromotionRepo promotions, BookingConfirmedEvent e, Acknowledgment ack) {
        String r;
        try { r = onBookingConfirmed(usages, promotions, e, ack); }
        catch (RuntimeException ex) { r = ex.getClass().getSimpleName() + (ex.getCause() != null ? " (có nguyên nhân gốc)" : ""); }
        System.out.println(label + " -> " + r + " | usages=" + usages.rows.size() + ", usageLimit(P1)=" + promotions.usageLimit.get("P1") + ", ack=" + ack.count);
    }
    public static void main(String[] args) {
        FakeUsageRepo usages = new FakeUsageRepo();
        FakePromotionRepo promotions = new FakePromotionRepo();
        promotions.usageLimit.put("P1", 10);
        Acknowledgment ack = new Acknowledgment();
        BookingConfirmedEvent bk1 = new BookingConfirmedEvent("BK1", "P1", "user_k", 20000);
        show("1 BK1 dùng voucher P1, giao lần đầu", usages, promotions, bk1, ack);
        show("2 CDC phát lại đúng sự kiện BK1", usages, promotions, bk1, ack);
        usages.rows.put("BK2", new PromotionUsage("BK2", "P1", "user_h", 20000)); usages.hideNextExists = true;
        show("3 BK2: exists=false nhưng save đụng UNIQUE (23505)", usages, promotions, new BookingConfirmedEvent("BK2", "P1", "user_h", 20000), ack);
        show("4 BK3 không dùng voucher", usages, promotions, new BookingConfirmedEvent("BK3", null, "user_v", 0), ack);
        usages.forcedSqlState = "23503";
        show("5 BK4 lỗi ràng buộc khác (23503)", usages, promotions, new BookingConfirmedEvent("BK4", "P1", "user_k", 20000), ack);
    }
}
```

**Kết quả cần thấy:** 5 dòng.
1. BK1 áp dụng: `usageLimit` 10 → 9.
2. Phát lại BK1 → `DUPLICATE`, vẫn 9.
3. Race 23505 → `DUPLICATE`, vẫn 9, có ack.
4. Không voucher → `SKIP`.
5. 23503 → `DataIntegrityViolationException` có nguyên nhân gốc, **ack giữ nguyên 4**.

```text
1 BK1 dùng voucher P1, giao lần đầu -> APPLIED | usages=1, usageLimit(P1)=9, ack=1
2 CDC phát lại đúng sự kiện BK1 -> DUPLICATE | usages=1, usageLimit(P1)=9, ack=2
3 BK2: exists=false nhưng save đụng UNIQUE (23505) -> DUPLICATE | usages=2, usageLimit(P1)=9, ack=3
4 BK3 không dùng voucher -> SKIP | usages=2, usageLimit(P1)=9, ack=4
5 BK4 lỗi ràng buộc khác (23503) -> DataIntegrityViolationException (có nguyên nhân gốc) | usages=2, usageLimit(P1)=9, ack=4
```

> **Quy định:** Không dùng công cụ AI, không chép từ nguồn ngoài; được xem mã nguồn và báo cáo của nhóm. Làm trên mã nguồn đã nộp. Xong thì chạy cho giảng viên xem; giảng viên có thể đưa thêm một bộ dữ liệu khác để thử.

**GV chấm:** ☐ ĐẠT ☐ KHÔNG ĐẠT · Tầng 3: ☐ Xác nhận ☐ Chưa xác nhận · Vấn đáp: ☐ Hiểu rõ ☐ Chép máy móc · GV ký: ________
