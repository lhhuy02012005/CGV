package com.cgv.catalogservice.service;

import com.cgv.catalogservice.dto.response.CinemaScheduleResponse;
import com.cgv.catalogservice.dto.response.MovieWithShowtimesResponse;
import com.cgv.catalogservice.dto.response.ShowtimeResponse;
import com.cgv.catalogservice.dto.response.ShowtimeSlotResponse;
import com.cgv.commondto.dto.PageResponse;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SeatAvailabilityEnricherTest {

    private static final UUID SOLD_SOME = UUID.randomUUID();
    private static final UUID SOLD_OUT = UUID.randomUUID();
    private static final UUID UNTOUCHED = UUID.randomUUID();

    /** Thay truy vấn seats/booking_seat_claims bằng số liệu cố định; UNTOUCHED không có trong kết quả. */
    private final SeatAvailabilityEnricher enricher = new SeatAvailabilityEnricher(null) {
        @Override
        Map<UUID, Integer> remainingSeats(Collection<UUID> showtimeIds) {
            return Map.of(SOLD_SOME, 77, SOLD_OUT, 0);
        }
    };

    @Test
    void replacesStoredSeatsWithRemainingSeats() {
        PageResponse<ShowtimeResponse> page = PageResponse.<ShowtimeResponse>builder()
                .data(List.of(showtime(SOLD_SOME, 80), showtime(SOLD_OUT, 80), showtime(UNTOUCHED, 80)))
                .pageNumber(0).pageSize(20).totalPages(1).totalElements(3)
                .build();

        PageResponse<ShowtimeResponse> result = enricher.apply(page);

        assertThat(result.getData()).extracting(ShowtimeResponse::availableSeats).containsExactly(77, 0, 80);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(page.getData().get(0).availableSeats()).isEqualTo(80); // không sửa đối tượng đang nằm trong cache
    }

    @Test
    void updatesSlotsInsideCinemaSchedule() {
        CinemaScheduleResponse schedule = new CinemaScheduleResponse(UUID.randomUUID(), "Rạp", "Địa chỉ", null, null,
                LocalDate.of(2026, 12, 5), List.of(new MovieWithShowtimesResponse(UUID.randomUUID(), "Phim", null,
                "T13", 120, "vi", null, List.of(slot(SOLD_SOME, 80), slot(UNTOUCHED, 120)))));

        CinemaScheduleResponse result = enricher.apply(schedule);

        assertThat(result.movies().get(0).showtimes()).extracting(ShowtimeSlotResponse::availableSeats)
                .containsExactly(77, 120);
    }

    @Test
    void keepsStoredValueWhenRemainingIsUnknown() {
        assertThat(SeatAvailabilityEnricher.remaining(80, Map.of(), SOLD_SOME)).isEqualTo(80);
        assertThat(SeatAvailabilityEnricher.remaining(null, Map.of(), SOLD_SOME)).isNull();
    }

    private static ShowtimeResponse showtime(UUID id, int capacity) {
        return new ShowtimeResponse(id, null, null, null, null, null, null, null, null, null, null, null,
                capacity, null, null, null);
    }

    private static ShowtimeSlotResponse slot(UUID id, int capacity) {
        return ShowtimeSlotResponse.builder().showtimeId(id).availableSeats(capacity).build();
    }
}
