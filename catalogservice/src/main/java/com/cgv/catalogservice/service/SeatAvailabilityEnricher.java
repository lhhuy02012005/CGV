package com.cgv.catalogservice.service;

import com.cgv.catalogservice.dto.response.CinemaScheduleResponse;
import com.cgv.catalogservice.dto.response.CinemaWithShowtimesResponse;
import com.cgv.catalogservice.dto.response.MovieNearbyCinemasResponse;
import com.cgv.catalogservice.dto.response.MovieWithShowtimesResponse;
import com.cgv.catalogservice.dto.response.ShowtimeResponse;
import com.cgv.catalogservice.dto.response.ShowtimeSlotResponse;
import com.cgv.commondto.dto.PageResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Tính số ghế còn trống thực tế của suất chiếu lúc trả response.
 *
 * Cột showtimes.available_seats chỉ được ghi lúc tạo/sửa suất: CatalogService không nhận sự kiện đặt/hủy vé
 * nên không tự trừ được. Số ghế còn trống = ghế đang hoạt động của phòng (bảng seats) trừ ghế đang bị giữ
 * trong bảng booking_seat_claims của BookingService (cùng CSDL, giống cách PaymentService đọc bảng bookings):
 * mỗi dòng claim là một ghế của đơn PAYMENT_PENDING/CONFIRMED/USED, bị xóa khi đơn hủy, hết hạn hay hoàn tiền.
 *
 * Gọi ở controller, sau lớp @Cacheable, để số ghế không bị cache giữ cũ.
 */
@Component
@Slf4j(topic = "SEAT-AVAILABILITY")
public class SeatAvailabilityEnricher {

    private static final String REMAINING_SEATS_SQL =
            "SELECT st.id AS showtime_id,"
                    + " (SELECT COUNT(*) FROM seats se WHERE se.room_id = st.room_id AND se.is_active = true)"
                    + " - (SELECT COUNT(*) FROM booking_seat_claims c WHERE c.showtime_id = st.id) AS remaining"
                    + " FROM showtimes st WHERE st.id IN (:ids)";

    private final NamedParameterJdbcTemplate jdbc;

    public SeatAvailabilityEnricher(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public ShowtimeResponse apply(ShowtimeResponse showtime) {
        if (showtime == null) {
            return null;
        }
        return withSeats(showtime, remainingSeats(Set.of(showtime.id())));
    }

    public PageResponse<ShowtimeResponse> apply(PageResponse<ShowtimeResponse> page) {
        if (page == null || page.getData() == null || page.getData().isEmpty()) {
            return page;
        }
        Map<UUID, Integer> remaining = remainingSeats(page.getData().stream()
                .map(ShowtimeResponse::id).collect(Collectors.toSet()));
        return PageResponse.<ShowtimeResponse>builder()
                .data(page.getData().stream().map(s -> withSeats(s, remaining)).toList())
                .pageNumber(page.getPageNumber())
                .pageSize(page.getPageSize())
                .totalPages(page.getTotalPages())
                .totalElements(page.getTotalElements())
                .build();
    }

    public MovieNearbyCinemasResponse apply(MovieNearbyCinemasResponse schedule) {
        if (schedule == null || schedule.cinemas() == null) {
            return schedule;
        }
        Map<UUID, Integer> remaining = remainingSeats(slotIds(schedule.cinemas().stream()
                .map(CinemaWithShowtimesResponse::showtimes)));
        List<CinemaWithShowtimesResponse> cinemas = schedule.cinemas().stream()
                .map(c -> new CinemaWithShowtimesResponse(c.cinemaId(), c.cinemaName(), c.address(),
                        c.regionId(), c.regionName(), c.latitude(), c.longitude(), c.distanceInKm(),
                        withSeats(c.showtimes(), remaining)))
                .toList();
        return new MovieNearbyCinemasResponse(schedule.movieId(), schedule.movieTitle(), schedule.posterUrl(),
                schedule.date(), schedule.availableRegions(), cinemas);
    }

    public CinemaScheduleResponse apply(CinemaScheduleResponse schedule) {
        if (schedule == null || schedule.movies() == null) {
            return schedule;
        }
        Map<UUID, Integer> remaining = remainingSeats(slotIds(schedule.movies().stream()
                .map(MovieWithShowtimesResponse::showtimes)));
        List<MovieWithShowtimesResponse> movies = schedule.movies().stream()
                .map(m -> new MovieWithShowtimesResponse(m.movieId(), m.movieTitle(), m.posterUrl(),
                        m.ageRating(), m.durationMinutes(), m.language(), m.supportedModes(),
                        withSeats(m.showtimes(), remaining)))
                .toList();
        return new CinemaScheduleResponse(schedule.cinemaId(), schedule.cinemaName(), schedule.address(),
                schedule.latitude(), schedule.longitude(), schedule.date(), movies);
    }

    /** Số ghế còn trống theo suất chiếu; lỗi truy vấn thì trả rỗng (giữ giá trị đang có trong response). */
    Map<UUID, Integer> remainingSeats(Collection<UUID> showtimeIds) {
        Set<UUID> ids = showtimeIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        try {
            Map<UUID, Integer> result = new HashMap<>();
            jdbc.query(REMAINING_SEATS_SQL, new MapSqlParameterSource("ids", ids), rs -> {
                result.put(rs.getObject("showtime_id", UUID.class), Math.max(0, rs.getInt("remaining")));
            });
            return result;
        } catch (DataAccessException e) {
            log.warn("Không tính được số ghế còn trống, giữ giá trị đã lưu: {}", e.getMessage());
            return Map.of();
        }
    }

    static Integer remaining(Integer stored, Map<UUID, Integer> remaining, UUID showtimeId) {
        return remaining.getOrDefault(showtimeId, stored);
    }

    private static Set<UUID> slotIds(Stream<List<ShowtimeSlotResponse>> groups) {
        return groups.filter(Objects::nonNull)
                .flatMap(List::stream)
                .map(ShowtimeSlotResponse::showtimeId)
                .collect(Collectors.toSet());
    }

    private static List<ShowtimeSlotResponse> withSeats(List<ShowtimeSlotResponse> slots, Map<UUID, Integer> remaining) {
        if (slots == null) {
            return null;
        }
        return slots.stream()
                .map(s -> new ShowtimeSlotResponse(s.showtimeId(), s.roomId(), s.roomName(), s.startTime(),
                        s.endTime(), s.format(), s.viewingMode(), s.language(), s.subtitleLanguage(),
                        s.basePrice(), remaining(s.availableSeats(), remaining, s.showtimeId()), s.status()))
                .toList();
    }

    private static ShowtimeResponse withSeats(ShowtimeResponse s, Map<UUID, Integer> remaining) {
        return new ShowtimeResponse(s.id(), s.movieId(), s.movieTitle(), s.roomResponse(), s.showDate(),
                s.startTime(), s.endTime(), s.language(), s.subtitleLanguage(), s.viewingMode(), s.format(),
                s.basePrice(), remaining(s.availableSeats(), remaining, s.id()), s.status(), s.createdAt(),
                s.updatedAt());
    }
}
