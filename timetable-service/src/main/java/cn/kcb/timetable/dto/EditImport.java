package cn.kcb.timetable.dto;

import java.util.List;

public record EditImport(long version, List<ImportRow> rows) {
}