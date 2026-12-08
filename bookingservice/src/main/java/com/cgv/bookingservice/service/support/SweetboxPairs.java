package com.cgv.bookingservice.service.support;

import com.cgv.commondto.grpc.SeatPricingInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ghế đôi (SWEETBOX) được lưu thành 2 ghế riêng (vd J7, J8) nhưng phải bán theo cặp.
 * Cặp được xác định giống sơ đồ ghế ở FE: trong cùng một hàng, các ghế SWEETBOX có số liền nhau
 * được ghép lần lượt từ trái sang (7-8, 9-10...); gặp số bị đứt quãng hoặc ghế loại khác thì bắt đầu cặp mới.
 * Ghế SWEETBOX lẻ cuối dãy (không có ghế bên cạnh) được coi là một ghế độc lập.
 */
public final class SweetboxPairs {

    private static final String SWEETBOX = "SWEETBOX";
    private static final Pattern LABEL = Pattern.compile("^([A-Za-z]+)(\\d+)$");

    private SweetboxPairs() {
    }

    /** seatId → seatId của ghế còn lại trong cặp, cho mọi ghế đôi có cặp. */
    public static Map<String, String> partners(Collection<SeatPricingInfo> roomSeats) {
        Map<String, List<int[]>> rows = new TreeMap<>();
        Map<String, String> idByKey = new HashMap<>();
        for (SeatPricingInfo seat : roomSeats) {
            if (!SWEETBOX.equalsIgnoreCase(seat.getSeatType())) continue;
            Matcher m = LABEL.matcher(seat.getSeatLabel() == null ? "" : seat.getSeatLabel().trim());
            if (!m.matches()) continue;
            String row = m.group(1).toUpperCase();
            int number = Integer.parseInt(m.group(2));
            rows.computeIfAbsent(row, r -> new ArrayList<>()).add(new int[]{number});
            idByKey.put(row + "#" + number, seat.getSeatId());
        }

        Map<String, String> partners = new HashMap<>();
        rows.forEach((row, numbers) -> {
            numbers.sort(Comparator.comparingInt(n -> n[0]));
            Integer open = null;
            Integer previous = null;
            for (int[] n : numbers) {
                int number = n[0];
                if (previous != null && number != previous + 1) open = null; // dãy bị đứt → bắt đầu cặp mới
                if (open == null) {
                    open = number;
                } else {
                    String left = idByKey.get(row + "#" + open);
                    String right = idByKey.get(row + "#" + number);
                    partners.put(left, right);
                    partners.put(right, left);
                    open = null;
                }
                previous = number;
            }
        });
        return partners;
    }
}
