package cn.kcb.timetable.dto;

import cn.kcb.common.api.Slot;
import java.time.LocalDate;
import java.util.List;

public record AdminNewTerm(long owner, String name, LocalDate monday, int weeks, String zone,
                           List<Slot> slots) {
}