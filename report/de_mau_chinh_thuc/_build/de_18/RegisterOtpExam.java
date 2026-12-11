import java.util.*;

public class RegisterOtpExam {
    // ----- giả lập các lớp của IdentityService / CommonDTO (đã viết sẵn) -----
    enum ErrorCode {
        BAD_REQUEST(400), TOO_MANY_REQUESTS(429);
        final int status; ErrorCode(int s) { status = s; }
    }
    static class BusinessException extends RuntimeException {
        final ErrorCode errorCode;
        BusinessException(ErrorCode c, String m) { super(m); errorCode = c; }
    }
    record UserRegistrationRequest(String email, String phone, String fullName) { }
    record NotificationEvent(String email, String otp) { }
    record UserResponse(String email, String fullName) { }
    record ApiError(int status, String errorCode, String message) {
        @Override public String toString() { return "HTTP " + status + " {errorCode=" + errorCode + ", message=" + message + "}"; }
    }
    static long now = 0;                                              // đồng hồ giả (giây)
    static class FakeRedis {                                          // value + hạn
        final Map<String, String> v = new HashMap<>(); final Map<String, Long> exp = new HashMap<>();
        String get(String k) { Long e = exp.get(k); if (e != null && e <= now) { v.remove(k); exp.remove(k); } return v.get(k); }
        void set(String k, String val, long ttl) { v.put(k, val); exp.put(k, now + ttl); }
        long incr(String k) { long n = Long.parseLong(v.getOrDefault(k, "0")) + 1; v.put(k, String.valueOf(n)); return n; }
        void delete(String k) { v.remove(k); exp.remove(k); }
    }
    static final FakeRedis redis = new FakeRedis();
    static final Set<String> emails = new LinkedHashSet<>(), phones = new HashSet<>(); // UserRepository.existsByEmail / existsByPhone
    static final Map<String, String> pendingNames = new HashMap<>();
    static final List<NotificationEvent> kafka = new ArrayList<>();                    // topic "notification.send"
    static final Deque<String> otpSource = new ArrayDeque<>(List.of("482915", "730264", "115908")); // thay SecureRandom để đề cho ra kết quả cố định
    static final String OTP_KEY_PREFIX = "OTP:", ATTEMPT_KEY_PREFIX = "OTP_ATTEMPT:";
    static final long OTP_TTL = 300; static final int MAX_ATTEMPTS = 5;

    // TODO 1 : AuthenticationServiceImpl.initiateRegistration(request)
    // - email đã có -> BAD_REQUEST "Email đã tồn tại trong hệ thống!"
    // - phone khác null/rỗng và đã có -> BAD_REQUEST "Số điện thoại đã được đăng ký trong hệ thống!"
    // - otp = otpSource.removeFirst(); redis.set(OTP_KEY_PREFIX + email, otp, OTP_TTL); redis.delete(ATTEMPT_KEY_PREFIX + email)
    // - pendingNames.put(email, fullName); kafka.add(new NotificationEvent(email, otp))
    // @STUB
    static void initiateRegistration(UserRegistrationRequest r) {
        if (emails.contains(r.email())) throw new BusinessException(ErrorCode.BAD_REQUEST, "Email đã tồn tại trong hệ thống!");
        if (r.phone() != null && !r.phone().isBlank() && phones.contains(r.phone()))
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Số điện thoại đã được đăng ký trong hệ thống!");
        String otp = otpSource.removeFirst();
        redis.set(OTP_KEY_PREFIX + r.email(), otp, OTP_TTL);
        redis.delete(ATTEMPT_KEY_PREFIX + r.email());
        pendingNames.put(r.email(), r.fullName());
        kafka.add(new NotificationEvent(r.email(), otp));
    }

    // TODO 2 : verifyAndRegister(email, otp) – source + BỔ SUNG giới hạn số lần nhập sai
    // - stored = redis.get(OTP_KEY_PREFIX + email); null -> BAD_REQUEST "Mã OTP đã hết hạn hoặc không tồn tại!"
    // - otp khác stored: n = redis.incr(ATTEMPT_KEY_PREFIX + email);
    //       n >= MAX_ATTEMPTS -> xóa OTP, ném TOO_MANY_REQUESTS "Nhập sai OTP quá 5 lần, vui lòng yêu cầu mã mới!"
    //       ngược lại       -> BAD_REQUEST "Mã OTP không chính xác!"
    // - đúng: emails.add(email); xóa OTP và bộ đếm; trả new UserResponse(email, pendingNames.get(email))
    // @STUB return null;
    static UserResponse verifyAndRegister(String email, String otp) {
        String stored = redis.get(OTP_KEY_PREFIX + email);
        if (stored == null) throw new BusinessException(ErrorCode.BAD_REQUEST, "Mã OTP đã hết hạn hoặc không tồn tại!");
        if (!stored.equals(otp)) {
            long n = redis.incr(ATTEMPT_KEY_PREFIX + email);
            if (n >= MAX_ATTEMPTS) {
                redis.delete(OTP_KEY_PREFIX + email);
                throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "Nhập sai OTP quá 5 lần, vui lòng yêu cầu mã mới!");
            }
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Mã OTP không chính xác!");
        }
        emails.add(email);
        redis.delete(OTP_KEY_PREFIX + email); redis.delete(ATTEMPT_KEY_PREFIX + email);
        return new UserResponse(email, pendingNames.get(email));
    }

    // TODO 3 : toResponse – BusinessException -> errorCode.status, errorCode.name(), message; còn lại -> 500 "INTERNAL_ERROR" "Lỗi hệ thống"
    // @STUB return null;
    static ApiError toResponse(Throwable t) {
        if (t instanceof BusinessException b) return new ApiError(b.errorCode.status, b.errorCode.name(), b.getMessage());
        return new ApiError(500, "INTERNAL_ERROR", "Lỗi hệ thống");
    }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 200 " + r + " | kafka=" + kafka.size()); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t) + " | kafka=" + kafka.size()); }
    }
    public static void main(String[] args) {
        emails.add("old@cgv.vn"); phones.add("0901234567");
        show("1 đăng ký email đã có", () -> { initiateRegistration(new UserRegistrationRequest("old@cgv.vn", null, "A")); return "OTP sent"; });
        show("2 đăng ký trùng số điện thoại", () -> { initiateRegistration(new UserRegistrationRequest("khanh@cgv.vn", "0901234567", "Khanh")); return "OTP sent"; });
        show("3 khanh@ đăng ký (phone rỗng)", () -> { initiateRegistration(new UserRegistrationRequest("khanh@cgv.vn", " ", "Nguyễn Văn Khanh")); return "OTP sent"; });
        show("4 khanh@ nhập sai OTP", () -> verifyAndRegister("khanh@cgv.vn", "000000"));
        show("5 khanh@ nhập đúng 482915", () -> verifyAndRegister("khanh@cgv.vn", "482915"));
        show("6 khanh@ dùng lại OTP cũ", () -> verifyAndRegister("khanh@cgv.vn", "482915"));
        show("7 huy@ đăng ký", () -> { initiateRegistration(new UserRegistrationRequest("huy@cgv.vn", "0911111111", "Lê Hữu Huy")); return "OTP sent"; });
        now += 301;
        show("8 huy@ nhập đúng nhưng sau 301 giây", () -> verifyAndRegister("huy@cgv.vn", "730264"));
        show("9 vinh@ đăng ký", () -> { initiateRegistration(new UserRegistrationRequest("vinh@cgv.vn", null, "Vũ Hồng Vĩnh Khang")); return "OTP sent"; });
        for (int i = 1; i <= 4; i++) { try { verifyAndRegister("vinh@cgv.vn", "99999" + i); } catch (BusinessException ignored) { } }
        show("10 vinh@ nhập sai lần thứ 5", () -> verifyAndRegister("vinh@cgv.vn", "999995"));
        show("11 vinh@ nhập đúng sau khi bị khóa", () -> verifyAndRegister("vinh@cgv.vn", "115908"));
        show("12 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("keycloak admin token expired at http://keycloak:8080"); });
    }
}
