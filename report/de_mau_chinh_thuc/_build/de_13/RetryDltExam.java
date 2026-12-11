import java.util.*;

public class RetryDltExam {
    // ----- giả lập Spring Kafka listener container (đã viết sẵn) -----
    record ConsumerRecord(String topic, int partition, long offset, String key, String value) { }
    record DltRecord(String topic, int partition, String key, String exceptionHeader) {
        @Override public String toString() { return topic + "[p=" + partition + ", key=" + key + ", x-exception=" + exceptionHeader + "]"; }
    }
    static class BusinessException extends RuntimeException { BusinessException(String m) { super(m); } }                       // lỗi dữ liệu: thử lại cũng vô ích
    static class DeserializationException extends RuntimeException { DeserializationException(String m) { super(m); } }         // payload hỏng
    static class TransientDataAccessException extends RuntimeException { TransientDataAccessException(String m) { super(m); } } // DB/mạng chập chờn
    interface Listener { void onMessage(ConsumerRecord r); }

    static final int MAX_ATTEMPTS = 3;          // 1 lần đầu + 2 lần thử lại  (FixedBackOff(1000, 2))
    static final long BACKOFF_MS = 1000;
    static final List<Long> sleeps = new ArrayList<>();          // thay cho Thread.sleep: ghi lại thời gian chờ
    static final List<DltRecord> dlt = new ArrayList<>();         // DeadLetterPublishingRecoverer gửi vào đây
    static final Map<Integer, Long> committed = new TreeMap<>();  // partition -> offset đã commit (ack)
    static void commit(ConsumerRecord r) { committed.put(r.partition(), r.offset()); }
    static void sleep(long ms) { sleeps.add(ms); }
    static int partitionFor(String key, int partitions) { return Math.floorMod(key.hashCode(), partitions); } // mô phỏng partitioner theo key

    // TODO (Phần B): handle(record, listener) – DefaultErrorHandler + DeadLetterPublishingRecoverer
    // - gọi listener.onMessage(record) tối đa MAX_ATTEMPTS lần; giữa hai lần gọi sleep(BACKOFF_MS)
    // - thành công -> commit(record); trả "OK sau " + n + " lần"
    // - BusinessException hoặc DeserializationException: KHÔNG thử lại -> gửi DLT ngay
    // - hết MAX_ATTEMPTS lần vẫn lỗi -> gửi DLT
    // - gửi DLT: dlt.add(new DltRecord(record.topic() + ".DLT", record.partition(), record.key(), tên lớp ngoại lệ (getSimpleName)));
    //   rồi commit(record) (để partition chạy tiếp, không kẹt); trả "DLT sau " + n + " lần"
    // @STUB return null;
    static String handle(ConsumerRecord record, Listener listener) {
        for (int attempt = 1; ; attempt++) {
            try {
                listener.onMessage(record);
                commit(record);
                return "OK sau " + attempt + " lần";
            } catch (RuntimeException e) {
                boolean fatal = e instanceof BusinessException || e instanceof DeserializationException;
                if (fatal || attempt >= MAX_ATTEMPTS) {
                    dlt.add(new DltRecord(record.topic() + ".DLT", record.partition(), record.key(), e.getClass().getSimpleName()));
                    commit(record);
                    return "DLT sau " + attempt + " lần";
                }
                sleep(BACKOFF_MS);
            }
        }
    }

    static void show(String label, ConsumerRecord r, Listener l) {
        sleeps.clear();
        String res = handle(r, l);
        System.out.println(label + " -> " + res + " | sleeps=" + sleeps + ", committed=" + committed + ", dlt=" + dlt);
    }
    public static void main(String[] args) {
        String t = "payment.completed";
        int[] calls = new int[1];
        show("1 BK1 xử lý ngay được", new ConsumerRecord(t, 0, 10, "BK1", "{...}"), r -> { });
        calls[0] = 0;
        show("2 BK2 DB chập chờn 1 lần", new ConsumerRecord(t, 1, 20, "BK2", "{...}"),
                r -> { if (++calls[0] == 1) throw new TransientDataAccessException("DB timeout"); });
        show("3 BK3 DB lỗi mãi", new ConsumerRecord(t, 2, 30, "BK3", "{...}"), r -> { throw new TransientDataAccessException("DB timeout"); });
        show("4 BK4 số tiền không khớp", new ConsumerRecord(t, 0, 11, "BK4", "{...}"), r -> { throw new BusinessException("Số tiền thanh toán không khớp đơn vé!"); });
        show("5 BK5 payload hỏng", new ConsumerRecord(t, 1, 21, "BK5", "{oops"), r -> { throw new DeserializationException("Unexpected character"); });
        System.out.println("6 hai sự kiện của BK7 (created, confirmed) -> partition " + partitionFor("BK7", 3) + " và " + partitionFor("BK7", 3)
                + " | BK8 -> partition " + partitionFor("BK8", 3));
    }
}
