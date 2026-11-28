package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import lombok.Data;

@Data
@TableName("empty_week")
public class EmptyWeekEntity {
    private Long termId;
    private LocalDate monday;
}