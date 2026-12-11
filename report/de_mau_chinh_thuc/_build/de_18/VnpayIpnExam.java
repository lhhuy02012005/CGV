import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class VnpayIpnExam {
    // ----- giả lập PaymentService (đã viết sẵn) -----
    static final String SECRET = "DEMO_HASH_SECRET_KHONG_PHAI_KHOA_THAT";
    static final String TMN_CODE = "CGVDEMO1";
    static class Payment { final String txnRef, bookingId; final long amount; String status = "PENDING"; Payment(String t, String b, long a) { txnRef = t; bookingId = b; amount = a; } }
    static final Map<String, Payment> payments = new HashMap<>();   // findByTransactionIdForUpdate
    static final List<String> outbox = new ArrayList<>();           // outbox_payment_events (event_type:aggregate)

    // VnpayConfig.hmacSHA512 (đã viết sẵn)
    static String hmacSHA512(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            StringBuilder sb = new StringBuilder();
            for (byte b : mac.doFinal(data.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    // TODO (Phần B) 1 : buildHashData(fields) – chuỗi dữ liệu để ký, như VnpayConfig.hashAllFields
    // - BỎ các trường có giá trị null hoặc rỗng
    // - sắp tên trường tăng dần (thứ tự chữ cái)
    // - mỗi cặp "ten=" + URLEncoder.encode(giaTri, UTF_8), nối bằng "&"
    // @STUB return null;
    static String buildHashData(Map<String, String> fields) {
        StringJoiner sj = new StringJoiner("&");
        new TreeMap<>(fields).forEach((k, v) -> { if (v != null && !v.isEmpty()) sj.add(k + "=" + URLEncoder.encode(v, StandardCharsets.UTF_8)); });
        return sj.toString();
    }

    // TODO (Phần B) 2 : handleIpn(params) – trả RspCode theo đặc tả IPN của VNPay
    // 1. bỏ vnp_SecureHash, vnp_SecureHashType khỏi bản sao params; sign = hmacSHA512(SECRET, buildHashData(bản sao));
    //    so với vnp_SecureHash bằng MessageDigest.isEqual (so hằng thời gian); sai hoặc thiếu -> "97"
    // 2. vnp_TmnCode khác TMN_CODE -> "97"
    // 3. không có payment theo vnp_TxnRef -> "01"
    // 4. vnp_Amount khác String.valueOf(amount * 100) -> "04"   (VNPay gửi số tiền × 100)
    // 5. payment.status khác "PENDING" -> "02"   (đã xử lý; IPN gửi lại KHÔNG được xử lý lần 2)
    // 6. vnp_ResponseCode = "00" và vnp_TransactionStatus = "00" -> status "SUCCESS", outbox.add("PaymentCompletedEvent:" + bookingId)
    //    ngược lại -> status "FAILED", outbox.add("PaymentFailedEvent:" + bookingId)
    //    cả hai trường hợp trả "00" (đã nhận IPN thành công)
    // @STUB return null;
    static String handleIpn(Map<String, String> params) {
        Map<String, String> fields = new HashMap<>(params);
        String received = fields.remove("vnp_SecureHash");
        fields.remove("vnp_SecureHashType");
        String sign = hmacSHA512(SECRET, buildHashData(fields));
        if (received == null || !MessageDigest.isEqual(sign.getBytes(StandardCharsets.UTF_8), received.getBytes(StandardCharsets.UTF_8))) return "97";
        if (!TMN_CODE.equals(params.get("vnp_TmnCode"))) return "97";
        Payment p = payments.get(params.get("vnp_TxnRef"));
        if (p == null) return "01";
        if (!String.valueOf(p.amount * 100).equals(params.get("vnp_Amount"))) return "04";
        if (!"PENDING".equals(p.status)) return "02";
        if ("00".equals(params.get("vnp_ResponseCode")) && "00".equals(params.get("vnp_TransactionStatus"))) {
            p.status = "SUCCESS"; outbox.add("PaymentCompletedEvent:" + p.bookingId);
        } else {
            p.status = "FAILED"; outbox.add("PaymentFailedEvent:" + p.bookingId);
        }
        return "00";
    }

    static final Map<String, String> MESSAGE = Map.of("00", "Confirm Success", "01", "Order not found", "02", "Order already confirmed",
            "04", "Invalid amount", "97", "Invalid signature");
    static Map<String, String> ipn(String txnRef, long vnpAmount, String responseCode, String txnStatus) {
        Map<String, String> m = new HashMap<>();
        m.put("vnp_TmnCode", TMN_CODE); m.put("vnp_TxnRef", txnRef); m.put("vnp_Amount", String.valueOf(vnpAmount));
        m.put("vnp_ResponseCode", responseCode); m.put("vnp_TransactionStatus", txnStatus);
        m.put("vnp_OrderInfo", "Thanh toan ve CGV " + txnRef); m.put("vnp_BankCode", "NCB"); m.put("vnp_CardType", "");
        m.put("vnp_SecureHash", VNPAY_SIG.get(txnRef + "|" + vnpAmount + "|" + responseCode + "|" + txnStatus)); // chữ ký do VNPay tính sẵn
        return m;
    }
    // Chữ ký HMAC-SHA512 mà VNPay gửi kèm cho từng IPN của đề (VNPay tự tính ở phía họ, cùng SECRET)
    static final Map<String, String> VNPAY_SIG = Map.of(
            "TX1|18000000|00|00", "bd5429e28b5b1d8c7cffe82cd8adf6c9257901e5099e3a8126fc878e3406d600ce513eb4ab3eae5728a5f3da86d054afcbd203dcbfad67d6be180f933ac5e4da",
            "TX2|9000000|00|00", "b56869c3900063dbcdb6e648790753ed7a01ef8f61c761598f7b77705d41ed2d17d69bad4ca6526420a1e9880188dafc3dface78dd01600f07d82860599aea59",
            "TX2|100|00|00", "02139aa7c347eafa5d6e9ab0fb539c228fa93b8728bd6c63729c3c9af5176731e8bbdb1d9a1f4dba9504e82a597516b25b02043e248d7d8e3c1eaf2aedbec223",
            "TX9|100|00|00", "03e439d15b0010a15d9a6500b463bdc24e42b9e0a5f492c308303436e56f1e82c0f94dfd14849d1a409308264de7ac84a716309da356575a073345e9efbf047f",
            "TX2|9000000|24|02", "bfdc0338a71180f6028a404a5b7fcc66b1511b5776263177776ff1f054d803c0a79dee16987b852beeafe546471750ad4e98aa241511b71e2cdd72d6d755520c");
    static void show(String label, Map<String, String> params) {
        String code;
        try { code = handleIpn(params); } catch (RuntimeException e) { code = "99"; }
        Payment p = payments.get(params.get("vnp_TxnRef"));
        System.out.println(label + " -> {\"RspCode\":\"" + code + "\",\"Message\":\"" + (code == null ? "Unknown error" : MESSAGE.getOrDefault(code, "Unknown error")) + "\"}"
                + " | payment=" + (p == null ? "-" : p.status) + ", outbox=" + outbox);
    }
    public static void main(String[] args) {
        payments.put("TX1", new Payment("TX1", "BK1", 180000));
        payments.put("TX2", new Payment("TX2", "BK2", 90000));
        Map<String, String> sample = new HashMap<>(Map.of("vnp_TxnRef", "TX1", "vnp_Amount", "18000000", "vnp_OrderInfo", "Thanh toan ve CGV", "vnp_BankCode", ""));
        System.out.println("0 buildHashData -> " + buildHashData(sample));
        show("1 IPN TX1 thanh toán thành công", ipn("TX1", 18000000, "00", "00"));
        show("2 VNPay gửi lại IPN TX1", ipn("TX1", 18000000, "00", "00"));
        Map<String, String> tampered = ipn("TX2", 9000000, "00", "00"); tampered.put("vnp_Amount", "100");
        show("3 kẻ gian sửa vnp_Amount, giữ chữ ký cũ", tampered);
        show("4 chữ ký đúng nhưng số tiền lệch", ipn("TX2", 100, "00", "00"));
        show("5 TX9 không tồn tại", ipn("TX9", 100, "00", "00"));
        Map<String, String> otherShop = ipn("TX2", 9000000, "00", "00"); otherShop.put("vnp_TmnCode", "SHOPKHAC");
        show("6 IPN của merchant khác", otherShop);
        show("7 TX2 khách hủy thanh toán (mã 24)", ipn("TX2", 9000000, "24", "02"));
    }
}
