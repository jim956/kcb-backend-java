package cn.kcb.timetable.dto;

public record DemoLesson(String id, String name, String location, int period,
                         String startTime, String endTime) {
}