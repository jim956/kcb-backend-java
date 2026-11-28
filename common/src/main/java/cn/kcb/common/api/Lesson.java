package cn.kcb.common.api;

import java.time.LocalDate;
import java.time.LocalTime;

public record Lesson(long ruleId, String course, String location, LocalDate date, LocalDate originalDate,
                     int firstSlot, int lastSlot, LocalTime startTime, LocalTime endTime) {
}