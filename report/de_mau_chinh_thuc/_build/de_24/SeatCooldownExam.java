import java.util.*;

public class SeatCooldownExam {
    // ----- giả lập Redis có TTL theo đồng hồ giả (đã viết sẵn) -----
    static long now = 0; // giây
    static final Map<String, String> data = new TreeMap<>(); static final Map<String, Long> expireAt = new HashMap<>();
    static void purge(String k) { Long e = expireAt.get(k); if (e != null && e <= now) { data.remove(k); expireAt.remove(k); } }
    static String get(String k) { purge(k); return data.get(k); }
    static long increment(String k) { purge(k); long v = Long.parseLong(data.getOrDefault(k, "0")) + 1; data.put(k, String.valueOf(v)); return v; }
    static void expire(String k, long seconds) { if (data.containsKey(k)) expireAt.put(k, now + seconds); }
    static void set(String k, String v, long ttlSeconds) { data.put(k, v); expireAt.put(k, now + ttlSeconds); }
    static void delete(String k) { data.remove(k); expireAt.remove(k); }
    static long getExpire(String k) { purge(k); if (!data.containsKey(k)) return -2; Long e = expireAt.get(k); return e == null ? -1 : e - now; }
    static class BusinessException extends RuntimeException { BusinessException(String m) { super(m); } }

    static boolean cooldownEnabled = true;  // @Value("${booking.seat-lock.cooldown-enabled:false}")

    // TODO (Phần B) 1 : SeatLockServiceImpl.reportExpiredLock(userId) – người dùng để hết hạn phiên giữ ghế
    // - cooldown tắt, userId null/rỗng, "guest" hoặc "anonymous" (không phân biệt hoa thường) -> bỏ qua
    // - count = increment("user:expired_count:" + userId); expire(khóa đó, 3600)  (cửa sổ trượt 1 giờ)
    // - count >= 3 -> set("user:cooldown:" + userId, "COOLDOWN_ACTIVE", 900); delete khóa đếm; delete("user:active_showtime:" + userId)
    // @STUB
    static void reportExpiredLock(String userId) {
        if (!cooldownEnabled || userId == null || userId.isBlank() || userId.equalsIgnoreCase("guest") || userId.equalsIgnoreCase("anonymous")) return;
        String countKey = "user:expired_count:" + userId;
        long count = increment(countKey);
        expire(countKey, 3600);
        if (count >= 3) {
            set("user:cooldown:" + userId, "COOLDOWN_ACTIVE", 900);
            delete(countKey);
            delete("user:active_showtime:" + userId);
        }
    }

    // TODO (Phần B) 2 : kiểm tra cooldown ở đầu lockSeats(userId)
    // - chỉ khi cooldownEnabled: ttl = getExpire("user:cooldown:" + userId); ttl > 0 ->
    //   ném BusinessException("Tài khoản của bạn tạm thời bị khóa tính năng giữ ghế trong " + phút + " phút ...")
    //   với phút = làm tròn LÊN của ttl/60, tức (ttl + 59) / 60
    // - qua được -> trả "LOCKED"
    // @STUB return null;
    static String lockSeats(String userId) {
        if (cooldownEnabled) {
            long ttl = getExpire("user:cooldown:" + userId);
            if (ttl > 0) throw new BusinessException("Tài khoản của bạn tạm thời bị khóa tính năng giữ ghế trong " + (ttl + 59) / 60 + " phút ...");
        }
        return "LOCKED";
    }

    static void show(String label, Runnable r) {
        String res;
        try { r.run(); res = "ok"; } catch (BusinessException e) { res = "HTTP 400 " + e.getMessage(); }
        System.out.println(label + " -> " + res + " | redis=" + snapshot());
    }
    static void showLock(String label, String user) {
        String res;
        try { res = String.valueOf(lockSeats(user)); } catch (BusinessException e) { res = "HTTP 400 " + e.getMessage(); }
        System.out.println(label + " -> " + res + " | redis=" + snapshot());
    }
    static String snapshot() { Map<String, String> m = new TreeMap<>();
        for (String k : new ArrayList<>(data.keySet())) { purge(k); if (data.containsKey(k)) m.put(k, data.get(k) + (expireAt.containsKey(k) ? "(ttl " + (expireAt.get(k) - now) + ")" : "")); } return m.toString(); }

    public static void main(String[] args) {
        cooldownEnabled = false;
        show("1 cooldown TẮT (mặc định): user_v để hết hạn 3 lần", () -> { reportExpiredLock("user_v"); reportExpiredLock("user_v"); reportExpiredLock("user_v"); });
        cooldownEnabled = true;
        data.put("user:active_showtime:user_k", "ST1");
        show("2 user_k để hết hạn lần 1, 2", () -> { reportExpiredLock("user_k"); reportExpiredLock("user_k"); });
        show("3 user_k để hết hạn lần 3", () -> reportExpiredLock("user_k"));
        showLock("4 user_k giữ ghế ngay sau đó", "user_k");
        now += 870;
        showLock("5 sau 14 phút 30 giây", "user_k");
        now += 30;
        showLock("6 sau đủ 15 phút", "user_k");
        show("7 user_h để hết hạn 2 lần", () -> { reportExpiredLock("user_h"); reportExpiredLock("user_h"); });
        now += 3660;
        show("8 61 phút sau user_h hết hạn thêm 1 lần", () -> reportExpiredLock("user_h"));
        show("9 Guest để hết hạn", () -> reportExpiredLock("Guest"));
    }
}
