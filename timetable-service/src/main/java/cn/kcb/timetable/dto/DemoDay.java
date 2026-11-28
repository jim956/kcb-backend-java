package cn.kcb.timetable.dto;

import java.time.LocalDate;
import java.util.List;

public record DemoDay(LocalDate date, int weekday, List<DemoLesson> lessons) {
}