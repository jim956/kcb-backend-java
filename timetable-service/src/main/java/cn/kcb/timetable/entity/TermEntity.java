package cn.kcb.timetable.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import lombok.Data;

@Data
@TableName("term")
public class TermEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long owner;
    private String name;
    private LocalDate monday;
    private Integer weeks;
    private String zone;
    private Long version;
}