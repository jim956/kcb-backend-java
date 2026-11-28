package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("timetable_grant")
public class TimetableGrantEntity {
    private Long owner;
    private String audience;
    private Long target;
    private String detail;
}