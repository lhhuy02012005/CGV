package com.cgv.bookingservice;

import com.cgv.bookingservice.service.support.SweetboxPairs;
import com.cgv.commondto.grpc.SeatPricingInfo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SweetboxPairsTest {

    private static SeatPricingInfo seat(String label, String type) {
        return SeatPricingInfo.newBuilder().setSeatId(label).setSeatLabel(label).setSeatType(type).build();
    }

    @Test
    void pairsConsecutiveSweetboxSeatsFromTheLeft() {
        Map<String, String> partners = SweetboxPairs.partners(List.of(
                seat("J1", "SWEETBOX"), seat("J2", "SWEETBOX"), seat("J3", "SWEETBOX"), seat("J4", "SWEETBOX"),
                seat("I1", "VIP"), seat("I2", "VIP")));

        assertThat(partners).containsEntry("J1", "J2").containsEntry("J2", "J1")
                .containsEntry("J3", "J4").containsEntry("J4", "J3")
                .doesNotContainKeys("I1", "I2");
    }

    @Test
    void gapStartsANewPairAndLeavesALoneSeatUnpaired() {
        // J5 bị thiếu (lối đi): J3-J4 là một cặp, J6-J7 là cặp khác, J8 lẻ cuối dãy
        Map<String, String> partners = SweetboxPairs.partners(List.of(
                seat("J8", "SWEETBOX"), seat("J3", "SWEETBOX"), seat("J4", "SWEETBOX"),
                seat("J6", "SWEETBOX"), seat("J7", "SWEETBOX")));

        assertThat(partners).containsEntry("J3", "J4").containsEntry("J6", "J7").doesNotContainKey("J8");
    }

    @Test
    void sortsByNumberNotByLabelText() {
        Map<String, String> partners = SweetboxPairs.partners(List.of(
                seat("K10", "SWEETBOX"), seat("K9", "SWEETBOX"), seat("K12", "SWEETBOX"), seat("K11", "SWEETBOX")));

        assertThat(partners).containsEntry("K9", "K10").containsEntry("K11", "K12");
    }
}
