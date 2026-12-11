import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class ShowtimeExam {
    // ----- giả lập các lớp của CatalogService (đã viết sẵn) -----
    static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static final Instant NOW = Instant.parse("2026-11-13T03:00:00Z"); // 10:00 ngày 13/11/2026 giờ Việt Nam (đồng hồ giả)
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    record Movie(String id, LocalDate releaseDate, LocalDate endDate) { }
    record Showtime(String id, String roomId, LocalDate showDate, Instant startTime, Instant endTime, String status) {
        static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm").withZone(VIETNAM_ZONE);
        @Override public String toString() { return "Showtime[" + id + ", " + roomId + ", " + showDate + " " + HM.format(startTime) + "-" + HM.format(endTime) + ", " + status + "]"; }
    }
    record ShowtimeCreateRequest(String movieId, String roomId, LocalDate showDate, Instant startTime, Instant endTime) { }
    record ApiError(int status, String error, String message) {
        @Override public String toString() { return "HTTP " + status + " {error=" + error + ", message=" + message + "}"; }
    }
    static final Map<String, Movie> movieRepository = new HashMap<>();
    static final Set<String> roomRepository = new HashSet<>();
    static final List<Showtime> showtimeRepository = new ArrayList<>();
    static Instant vn(String dateTime) { return LocalDateTime.parse(dateTime.replace(' ', 'T')).atZone(VIETNAM_ZONE).toInstant(); }

    // TODO 1 : ShowtimeServiceImpl.validateShowtimeTime(showDate, startTime, endTime) – theo ĐÚNG thứ tự, lỗi -> IllegalArgumentException
    // - showDate trước ngày hôm nay (theo VIETNAM_ZONE, dùng NOW) -> "Ngày chiếu không được nhỏ hơn ngày hiện tại"
    // - endTime không sau startTime                              -> "Thời gian kết thúc phải sau thời gian bắt đầu"
    // - ngày của startTime theo VIETNAM_ZONE khác showDate       -> "Ngày chiếu phải trùng với ngày bắt đầu suất chiếu"
    // - startTime trước NOW                                       -> "Thời gian bắt đầu suất chiếu không được ở trong quá khứ"
    // @STUB
    static void validateShowtimeTime(LocalDate showDate, Instant startTime, Instant endTime) {
        LocalDate today = LocalDate.ofInstant(NOW, VIETNAM_ZONE);
        if (showDate.isBefore(today)) throw new IllegalArgumentException("Ngày chiếu không được nhỏ hơn ngày hiện tại");
        if (!endTime.isAfter(startTime)) throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu");
        if (!showDate.equals(startTime.atZone(VIETNAM_ZONE).toLocalDate())) throw new IllegalArgumentException("Ngày chiếu phải trùng với ngày bắt đầu suất chiếu");
        if (startTime.isBefore(NOW)) throw new IllegalArgumentException("Thời gian bắt đầu suất chiếu không được ở trong quá khứ");
    }

    // TODO 2 : ShowtimeServiceImpl.createShowtime(request) – theo ĐÚNG thứ tự trong source:
    // 1. movie không có -> EntityNotFoundException("Không tìm thấy movie với id: " + movieId)
    // 2. showDate trước releaseDate -> IAE "Ngày chiếu không được trước ngày phát hành phim";
    //    endDate != null và showDate sau endDate -> IAE "Ngày chiếu không được sau ngày kết thúc chiếu phim"
    // 3. room không có -> EntityNotFoundException("Không tìm thấy phòng với id: " + roomId)
    // 4. validateShowtimeTime(...)
    // 5. trùng lịch: cùng roomId, cùng showDate, status khác "CANCELLED", và s.start < end && s.end > start
    //    -> IAE "Phòng đã có suất chiếu trong khoảng thời gian này"
    // 6. lưu Showtime mới id = "SH" + (số suất hiện có + 1), status "SCHEDULED"; trả về
    // @STUB return null;
    static Showtime createShowtime(ShowtimeCreateRequest r) {
        Movie m = movieRepository.get(r.movieId());
        if (m == null) throw new EntityNotFoundException("Không tìm thấy movie với id: " + r.movieId());
        if (m.releaseDate() != null && r.showDate().isBefore(m.releaseDate())) throw new IllegalArgumentException("Ngày chiếu không được trước ngày phát hành phim");
        if (m.endDate() != null && r.showDate().isAfter(m.endDate())) throw new IllegalArgumentException("Ngày chiếu không được sau ngày kết thúc chiếu phim");
        if (!roomRepository.contains(r.roomId())) throw new EntityNotFoundException("Không tìm thấy phòng với id: " + r.roomId());
        validateShowtimeTime(r.showDate(), r.startTime(), r.endTime());
        boolean overlap = showtimeRepository.stream().anyMatch(s -> s.roomId().equals(r.roomId()) && s.showDate().equals(r.showDate())
                && !"CANCELLED".equals(s.status()) && s.startTime().isBefore(r.endTime()) && s.endTime().isAfter(r.startTime()));
        if (overlap) throw new IllegalArgumentException("Phòng đã có suất chiếu trong khoảng thời gian này");
        Showtime s = new Showtime("SH" + (showtimeRepository.size() + 1), r.roomId(), r.showDate(), r.startTime(), r.endTime(), "SCHEDULED");
        showtimeRepository.add(s);
        return s;
    }

    // TODO 3 : toResponse – IAE -> 400 "Bad Request"; EntityNotFoundException -> 404 "Not Found" (trả message);
    //          còn lại -> 500 "Internal Server Error", "Lỗi hệ thống"
    // @STUB return null;
    static ApiError toResponse(Throwable t) {
        if (t instanceof IllegalArgumentException) return new ApiError(400, "Bad Request", t.getMessage());
        if (t instanceof EntityNotFoundException) return new ApiError(404, "Not Found", t.getMessage());
        return new ApiError(500, "Internal Server Error", "Lỗi hệ thống");
    }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { Object r = a.run(); System.out.println(label + " -> HTTP 201 " + r); }
        catch (Throwable t) { System.out.println(label + " -> " + toResponse(t)); }
    }
    static ShowtimeCreateRequest req(String movie, String room, String date, String start, String end) {
        return new ShowtimeCreateRequest(movie, room, LocalDate.parse(date), vn(start), vn(end));
    }
    public static void main(String[] args) {
        movieRepository.put("M1", new Movie("M1", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 31)));
        movieRepository.put("M2", new Movie("M2", LocalDate.of(2026, 12, 18), null));
        roomRepository.add("R1");
        showtimeRepository.add(new Showtime("SH1", "R1", LocalDate.of(2026, 11, 20), vn("2026-11-20 19:00"), vn("2026-11-20 21:46"), "SCHEDULED"));
        showtimeRepository.add(new Showtime("SH2", "R1", LocalDate.of(2026, 11, 20), vn("2026-11-20 22:00"), vn("2026-11-20 23:30"), "CANCELLED"));
        show("1 R1 20/11 14:00-16:46", () -> createShowtime(req("M1", "R1", "2026-11-20", "2026-11-20 14:00", "2026-11-20 16:46")));
        show("2 R1 20/11 20:00-22:00 (đè SH1)", () -> createShowtime(req("M1", "R1", "2026-11-20", "2026-11-20 20:00", "2026-11-20 22:00")));
        show("3 R1 20/11 21:46-22:50 (sát giờ kết thúc SH1)", () -> createShowtime(req("M1", "R1", "2026-11-20", "2026-11-20 21:46", "2026-11-20 22:50")));
        show("4 R1 20/11 23:00-23:50 (chỉ đè SH2 đã hủy)", () -> createShowtime(req("M1", "R1", "2026-11-20", "2026-11-20 23:00", "2026-11-20 23:50")));
        show("5 phòng R2 không tồn tại", () -> createShowtime(req("M1", "R2", "2026-11-20", "2026-11-20 09:00", "2026-11-20 11:00")));
        show("6 ngày chiếu 12/11 (hôm qua)", () -> createShowtime(req("M1", "R1", "2026-11-12", "2026-11-12 19:00", "2026-11-12 21:00")));
        show("7 hôm nay 08:00 (đã qua 10:00)", () -> createShowtime(req("M1", "R1", "2026-11-13", "2026-11-13 08:00", "2026-11-13 09:30")));
        show("8 kết thúc trước bắt đầu", () -> createShowtime(req("M1", "R1", "2026-11-21", "2026-11-21 19:00", "2026-11-21 18:00")));
        show("9 showDate 20/11 nhưng bắt đầu 00:30 ngày 21/11 giờ VN", () -> createShowtime(req("M1", "R1", "2026-11-20", "2026-11-21 00:30", "2026-11-21 02:30")));
        show("10 M2 chiếu 01/12, phát hành 18/12", () -> createShowtime(req("M2", "R1", "2026-12-01", "2026-12-01 19:00", "2026-12-01 21:00")));
        show("11 lỗi bất ngờ (NullPointerException)", () -> { throw new NullPointerException("jdbc:postgresql://10.0.0.7:5432/cgv"); });
    }
}
