package cn.kcb.timetable;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AvailabilityTest {
    private Instant time(String hour){return Instant.parse("2026-09-07T"+hour+":00Z");}
    private Sharing.Gap gap(String a,String b){return new Sharing.Gap(time(a),time(b));}
    @Test void thresholdIncludesAnExactFortyFiveMinutes(){
        var busy=new ArrayList<>(List.of(gap("09:00","10:00"),gap("09:45","10:30"),gap("11:15","11:45")));
        assertEquals(List.of(gap("10:30","11:15")),Sharing.gaps(time("09:00"),time("12:00"),45,busy));
        busy.remove(2);
        assertEquals(List.of(gap("10:30","12:00")),Sharing.gaps(time("09:00"),time("12:00"),45,busy));
    }
}
