package cn.kcb.timetable.dto;

public record CreateImport(String fileId, long termId, String format) {
}