package cn.kcb.timetable.entity;

import java.time.LocalDate;
import lombok.Data;

@Data
public class EmptyWeekEntity {
    private Long termId;
    private LocalDate monday;
}