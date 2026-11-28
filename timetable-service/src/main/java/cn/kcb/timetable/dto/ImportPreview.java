package cn.kcb.timetable.dto;

import java.util.List;

public record ImportPreview(String id, long termId, String fileId, String format, String state,
                            long version, long baseVersion, long timetableVersion, String error,
                            int inserted, List<ImportRow> rows, List<Integer> conflictRows) {
}