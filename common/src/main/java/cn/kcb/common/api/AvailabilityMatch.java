package cn.kcb.common.api;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record AvailabilityMatch(List<Long> members, Long groupId, LocalDate date, LocalTime start,
                                LocalTime end, String zone, int minimumMinutes) {
}