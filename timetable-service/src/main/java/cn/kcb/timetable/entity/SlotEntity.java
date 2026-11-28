package cn.kcb.timetable.entity;

import java.time.LocalTime;
import lombok.Data;

@Data
public class SlotEntity {
    private Long termId;
    private Integer number;
    private LocalTime startTime;
    private LocalTime endTime;
}