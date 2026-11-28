package cn.kcb.timetable.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import cn.kcb.common.api.Gap;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AvailabilityTest {
    private Instant time(String hour) {
        return Instant.parse("2026-09-07T" + hour + ":00Z");
    }

    private Gap gap(String a, String b) {
        return new Gap(time(a), time(b));
    }

    @Test
    void thresholdIncludesAnExactFortyFiveMinutes() {
        var busy = new ArrayList<>(List.of(
                gap("09:00", "10:00"), gap("09:45", "10:30"), gap("11:15", "11:45")));
        assertEquals(List.of(gap("10:30", "11:15")),
                SharingServiceImpl.gaps(time("09:00"), time("12:00"), 45, busy));
        busy.remove(2);
        assertEquals(List.of(gap("10:30", "12:00")),
                SharingServiceImpl.gaps(time("09:00"), time("12:00"), 45, busy));
    }
}