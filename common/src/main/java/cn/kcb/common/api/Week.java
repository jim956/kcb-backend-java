package cn.kcb.common.api;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record Week(Term term, int teachingWeek, LocalDate monday, List<Slot> slots, List<Lesson> lessons,
                   LocalDate today, LocalTime now) {
}