package cn.kcb.timetable.dto;

public record ImportRow(int source, String course, String weekday, String first, String last,
                        String weeks, String location, boolean excluded, String evidence, String error) {
}