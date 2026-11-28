package cn.kcb.timetable.dto;

import java.util.List;

public record DemoWeek(int teachingWeek, String campusTimeZone, List<DemoDay> days) {
}