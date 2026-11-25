package cn.kcb.timetable;

import java.time.*;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;

@Configuration
public class ScheduleClock {
    @Bean Clock clock(@Value("${kcb.clock-instant:}") String instant) {
        return instant.isBlank() ? Clock.systemUTC() : Clock.fixed(Instant.parse(instant),ZoneOffset.UTC);
    }
}
