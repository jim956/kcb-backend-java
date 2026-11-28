package cn.kcb.timetable.dto;

public record GrantRequest(String audience, long target, String level) {
}