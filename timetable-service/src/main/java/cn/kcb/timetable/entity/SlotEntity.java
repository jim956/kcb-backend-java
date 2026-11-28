package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalTime;
import lombok.Data;

@Data
@TableName("slot")
public class SlotEntity {
    private Long termId;
    private Integer number;
    private LocalTime startTime;
    private LocalTime endTime;
}