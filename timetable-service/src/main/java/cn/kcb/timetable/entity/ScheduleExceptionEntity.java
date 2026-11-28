package cn.kcb.timetable.entity;

import java.time.LocalDate;
import lombok.Data;

@Data
public class ScheduleExceptionEntity {
    private Long ruleId;
    private LocalDate originalDate;
    private LocalDate targetDate;
    private Integer firstSlot;
    private Integer lastSlot;
}