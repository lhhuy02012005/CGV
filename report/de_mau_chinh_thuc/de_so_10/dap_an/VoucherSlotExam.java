import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

public class VoucherSlotExam {
    // ----- giả lập Redis (đã viết sẵn) -----
    // Mỗi lệnh lẻ (get/set/incr/decr/del) là nguyên tử, nhưng GIỮA hai lệnh thì luồng khác chen vào được.
    // eval(...) mô phỏng EVAL một Lua script: Redis chạy trọn script, không xen lệnh của client khác.
    static class FakeRedis {
        private final Map<String, Integer> data = new ConcurrentHashMap<>();
        Integer get(String k) { pause(); return data.get(k); }   // pause() làm lộ race nếu không dùng eval
        void set(String k, int v) { data.put(k, v); }
        int incr(String k) { return data.merge(k, 1, Integer::sum); }
        int decr(String k) { return data.merge(k, -1, Integer::sum); }
        void del(String k) { data.remove(k); }
        synchronized <T> T eval(Supplier<T> script) { return script.get(); }
        private static void pause() { try { Thread.sleep(1); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    }
    static String slotKey(String promoId) { return "{promo:" + promoId + "}:slots"; }
    static String userKey(String promoId, String userId) { return "{promo:" + promoId + "}:user:" + userId; }

    // TODO (Phần B): reserve = voucher_reserve.lua
    static long reserve(FakeRedis redis, String promoId, String userId, int maxUsesPerUser, int initialSlotsIfAbsent) {
        return redis.eval(() -> {
            Integer held = redis.get(userKey(promoId, userId));
            if (held != null && held >= maxUsesPerUser) return -2L;
            Integer slots = redis.get(slotKey(promoId));
            if (slots == null) { slots = initialSlotsIfAbsent; redis.set(slotKey(promoId), slots); }
            if (slots <= 0) return -1L;
            redis.decr(slotKey(promoId));
            redis.incr(userKey(promoId, userId));
            return 1L;
        });
    }

    // release = voucher_release.lua (đã viết sẵn): bước bù trừ khi đơn bị hủy/hết hạn
    static long release(FakeRedis redis, String promoId, String userId) {
        return redis.eval(() -> {
            Integer held = redis.get(userKey(promoId, userId));
            if (held != null && held > 0) {
                if (redis.decr(userKey(promoId, userId)) <= 0) redis.del(userKey(promoId, userId));
                redis.incr(slotKey(promoId));
                return 1L;
            }
            return 0L;
        });
    }

    public static void main(String[] args) throws Exception {
        FakeRedis redis = new FakeRedis();
        // 1. 200 người dùng khác nhau cùng giữ voucher FLASH3 chỉ còn 3 lượt (giống k6-voucher-race-condition.js)
        ExecutorService pool = Executors.newFixedThreadPool(50);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger(), soldOut = new AtomicInteger(), other = new AtomicInteger();
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 1; i <= 200; i++) {
            String user = "user_" + i;
            fs.add(pool.submit(() -> {
                start.await();
                long r = reserve(redis, "FLASH3", user, 1, 3);
                (r == 1 ? ok : r == -1 ? soldOut : other).incrementAndGet();
                return null;
            }));
        }
        start.countDown();
        for (Future<?> f : fs) f.get();
        pool.shutdown();
        System.out.println("1 200 user tranh FLASH3 (3 lượt) -> success=" + ok + ", hetLuot=" + soldOut + ", khac=" + other + ", slots=" + redis.get(slotKey("FLASH3")));
        // 2-5. một người dùng với voucher P2 còn 5 lượt, mỗi người tối đa 1 lần
        System.out.println("2 user_k giữ P2 lần 1 -> " + reserve(redis, "P2", "user_k", 1, 5) + " | slots=" + redis.get(slotKey("P2")));
        System.out.println("3 user_k giữ P2 lần 2 -> " + reserve(redis, "P2", "user_k", 1, 5) + " | slots=" + redis.get(slotKey("P2")));
        System.out.println("4 bù trừ: trả P2 của user_k -> " + release(redis, "P2", "user_k") + " | slots=" + redis.get(slotKey("P2")));
        System.out.println("5 bù trừ chạy lặp lần 2 -> " + release(redis, "P2", "user_k") + " | slots=" + redis.get(slotKey("P2")));
        // 6. P3 chưa có key trên Redis, DB cho biết đã dùng hết (initialSlots = 0)
        System.out.println("6 user_h giữ P3 (DB còn 0 lượt) -> " + reserve(redis, "P3", "user_h", 1, 0) + " | slots=" + redis.get(slotKey("P3")));
    }
}
