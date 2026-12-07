package com.cgv.bookingservice.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DashboardStatisticsResponse {
    BigDecimal revenueToday;
    BigDecimal revenueThisWeek;
    BigDecimal revenueTotal;
    long ticketsSoldToday;
    long ticketsSoldTotal;
    long activeBookingsCount;
    Map<String, Long> statusBreakdown;
    /** 7 ngày gần nhất, amount tính bằng TRIỆU đồng (giữ nguyên cho các nơi đang dùng). */
    List<DailyRevenueItem> weeklyRevenue;
    /** 60 ngày gần nhất (cũ → mới, phần tử cuối là hôm nay), amount tính bằng ĐỒNG, đủ cho biểu đồ 30 ngày + kỳ trước. */
    List<DailyRevenuePoint> dailyRevenue;
    List<TopMovieItem> topMovies;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class DailyRevenueItem {
        String day;
        String date;
        BigDecimal amount;
        long count;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class DailyRevenuePoint {
        String date;
        String day;
        BigDecimal amount;
        long bookings;
        long tickets;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class TopMovieItem {
        String movieId;
        String movieTitle;
        String posterUrl;
        long bookingCount;
        BigDecimal totalAmount;
    }
}
