package cn.kcb.timetable.dto;

import java.time.LocalDate;
import java.util.List;

public record OverlayRequest(List<Long> members, Long groupId, LocalDate date) {
}