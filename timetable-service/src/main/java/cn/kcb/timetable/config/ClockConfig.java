package cn.kcb.timetable.config;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ClockConfig {
    @Bean
    public Clock clock(@Value("${kcb.clock-instant:}") String instant) {
        return instant.isBlank() ? Clock.systemUTC() : Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
    }
}