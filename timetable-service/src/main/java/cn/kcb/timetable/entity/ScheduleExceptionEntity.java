package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import lombok.Data;

@Data
@TableName("schedule_exception")
public class ScheduleExceptionEntity {
    private Long ruleId;
    private LocalDate originalDate;
    private LocalDate targetDate;
    private Integer firstSlot;
    private Integer lastSlot;
}